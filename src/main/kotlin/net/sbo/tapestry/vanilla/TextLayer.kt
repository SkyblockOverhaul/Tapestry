package net.sbo.tapestry.vanilla

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.SkyBlockHud
import net.sbo.tapestry.api.StylePart
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.mixin.HudTextAccessor
import net.sbo.tapestry.skyblock.ElementLook
import net.sbo.tapestry.skyblock.Looks
import net.sbo.tapestry.skyblock.ServerIcons
import net.sbo.tapestry.skyblock.ServerIcons.serverText
import net.sbo.tapestry.skyblock.tablist.ServerPalette
import net.sbo.tapestry.skyblock.tablist.TabLine
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span
import net.sbo.weaveui.fabric.WeaveUIHud
import kotlin.math.ceil

/**
 * A single centered line of Minecraft in an own font and frame. The text, its time on screen and its fading stay vanilla.
 * The document is built again only when the text, the style or one of ten fading steps changes.
 * The editor always shows the layer, with [sample] while Minecraft has nothing to say.
 */
internal abstract class TextLayer(private val sample: Component) : LayerReplacement {
    protected abstract val layer: VanillaLayer

    /** The current text, or null while nothing shows. The same object means the same text. */
    protected abstract fun read(mc: Minecraft, hud: HudTextAccessor): Component?

    /** From 1 to 0 while the text fades out. */
    protected abstract fun alpha(hud: HudTextAccessor): Float

    /** Distance of the vanilla text line to the bottom of the screen. */
    protected abstract fun offset(mc: Minecraft): Int

    protected abstract fun switched(settings: EditorSettings): Boolean

    override val parts = listOf(
        StylePart(Looks.FRAME, "Frame", linkedMapOf(
            StyleProp.PADDING to "3", StyleProp.RADIUS to "4", StyleProp.BACKGROUND to CLEAR, StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE
        ).withImage()),
        StylePart(Looks.TEXT, "Text", linkedMapOf(
            StyleProp.FONT to Looks.FONT, StyleProp.COLOR to "", StyleProp.SIZE to "9", StyleProp.SHADOW to "true",
            StyleProp.SERVER_ICONS to ServerIcons.AUTO
        ))
    )

    private val look = ElementLook(parts)

    final override var enabled = false
        private set
    private var hud: WeaveUIHud? = null
    private var built = false
    private var text: Component? = null
    private var step = 0
    private var palette = -1

    /** Drawn by the layer in place of vanilla. Allocated once. */
    val element = HudElement { ctx, _ -> draw(ctx) }

    override fun configure(settings: EditorSettings) {
        enabled = switched(settings)
        if (look.update(settings.styles[layer.id].orEmpty())) built = false
        if (!enabled) release()
    }

    override fun release() {
        hud?.unmount()
        hud = null
        built = false
        text = null
    }

    private fun draw(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        val source = mc.gui.hud as HudTextAccessor
        val live = read(mc, source)
        val alpha = if (live == null) 1f else alpha(source)
        val next = live ?: if (mc.gui.screen() is HudEditorScreen) sample else return
        val fade = ceil(alpha.coerceIn(0f, 1f) * STEPS).toInt()
        if (fade == 0) return
        ServerPalette.follow(mc.level)
        val document = hud ?: WeaveUIHud(STYLES).also { hud = it }
        if (!built || step != fade || palette != ServerPalette.revision || text !== next && text != next) {
            built = true
            text = next
            step = fade
            palette = ServerPalette.revision
            document.render { content(TabLine.of(next)) }
            VanillaHud.unmeasured { document.draw(ctx, -OFF_SCREEN, -OFF_SCREEN) }
        }
        if (document.width <= 0f) return
        val scale = layer.scale
        val x = (ctx.guiWidth() / 2f - document.width / 2f).toInt().toFloat()
        val y = (ctx.guiHeight() - offset(mc) + (LINE - document.height) / 2f).toInt().toFloat()
        val pose = ctx.pose()
        pose.pushMatrix()
        pose.translate(x, y)
        pose.scale(1f / scale, 1f / scale)
        try {
            document.draw(ctx, 0f, 0f, scale)
        } finally {
            pose.popMatrix()
        }
        VanillaHud.cover(ctx, x, y, document.width, document.height)
    }

    private fun NodeBuilder.content(line: TabLine) {
        val css = look.css(Looks.TEXT)
        val color = look.color(Looks.TEXT, StyleProp.COLOR)?.let(StyleProp::rgba)
        val shadow = look.value(Looks.TEXT, StyleProp.SHADOW) != "false"
        val smooth = ServerIcons.smooth(look.value(Looks.TEXT, StyleProp.SERVER_ICONS), look.value(Looks.TEXT, StyleProp.FONT))
        div(className = "text-layer", style = look.css(Looks.FRAME) + "opacity: ${step * 100 / STEPS}%;", key = look.revision) {
            div(className = "text-line", style = (if (shadow) "text-shadow: 1px 1px 0 rgba(0, 0, 0, 0.75); " else "") + css) {
                for (part in line.cut(0)) span(style = part.css(color)) { serverText(part.text, smooth, shadow) }
            }
        }
    }

    companion object {
        private const val CLEAR = "#0e0e1000"
        private const val OUTLINE = "#ffffff59"
        private const val STEPS = 10
        private const val LINE = 9f
        private const val OFF_SCREEN = 10_000f
        private val STYLES = listOf("tapestry:skyblock.css")

        /** The frame image rows, the same for every frame. */
        fun MutableMap<StyleProp, String>.withImage() = apply {
            this[StyleProp.IMAGE] = ""
            this[StyleProp.IMAGE_MODE] = "stretch"
            this[StyleProp.IMAGE_X] = StyleProp.CENTER.toString()
            this[StyleProp.IMAGE_Y] = StyleProp.CENTER.toString()
            this[StyleProp.SLICE] = StyleProp.DEFAULT_SLICE.toString()
            this[StyleProp.EDGE] = ""
            this[StyleProp.SLICE_FILL] = "true"
            this[StyleProp.SMOOTH] = "false"
        }
    }
}

/** The name of a newly selected item. */
internal object HeldItemName : TextLayer(Component.literal("Held item name").withStyle(ChatFormatting.GOLD)) {
    private const val FADE_TICKS = 10f
    private var stack: ItemStack? = null
    private var name: Component? = null

    override val layer get() = VanillaHud.heldItem

    override fun switched(settings: EditorSettings) = settings.customHeldItem

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customHeldItem = on)

    /** Builds the name like Minecraft: rarity color and italics for renamed items, both below the own style of the name. */
    override fun read(mc: Minecraft, hud: HudTextAccessor): Component? {
        val item = hud.`tapestry$heldItem`()
        if (hud.`tapestry$heldItemTime`() <= 0 || item.isEmpty) return null
        if (stack !== item) {
            stack = item
            val built = Component.empty().append(item.hoverName).withStyle(item.rarity.color())
            name = if (item.has(DataComponents.CUSTOM_NAME)) built.withStyle(ChatFormatting.ITALIC) else built
        }
        return name
    }

    override fun alpha(hud: HudTextAccessor) = hud.`tapestry$heldItemTime`() / FADE_TICKS

    override fun offset(mc: Minecraft) = if (mc.gameMode?.canHurtPlayer() == false) 45 else 59

    override fun release() {
        super.release()
        stack = null
        name = null
    }
}

/** The action bar text. While stat bars are on it only shows what they leave over, like vanilla does then. */
internal object ActionBarText : TextLayer(Component.literal("Action bar text")) {
    private const val FADE_TICKS = 20f

    override val layer get() = VanillaHud.actionBar

    override fun switched(settings: EditorSettings) = settings.customActionBar

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customActionBar = on)

    override fun read(mc: Minecraft, hud: HudTextAccessor): Component? {
        if (hud.`tapestry$actionBarTime`() <= 0) return null
        return SkyBlockHud.remainingText(hud.`tapestry$actionBar`())?.takeIf { it.string.isNotBlank() }
    }

    override fun alpha(hud: HudTextAccessor) = hud.`tapestry$actionBarTime`() / FADE_TICKS

    override fun offset(mc: Minecraft) = 72
}
