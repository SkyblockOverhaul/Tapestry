package net.sbo.tapestry.vanilla.text

import kotlin.math.ceil
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.currentEditor
import net.sbo.tapestry.mixin.hud.HudTextAccessor
import net.sbo.tapestry.skyblock.ServerIcons
import net.sbo.tapestry.skyblock.ServerIcons.serverText
import net.sbo.tapestry.skyblock.tablist.ServerPalette
import net.sbo.tapestry.skyblock.tablist.content.TabLine
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.vanilla.DocumentLayer
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

/**
 * A single centered line of Minecraft in an own font and frame. The text, its time on screen and its fading stay vanilla.
 * The editor always shows the layer, with [sample] while Minecraft has nothing to say.
 */
internal abstract class TextLayer(private val sample: Component) : DocumentLayer() {
    /** The current text, or null while nothing shows. Runs every frame. The same object means the same text. */
    protected abstract fun read(mc: Minecraft, hud: HudTextAccessor): Component?

    protected abstract fun alpha(hud: HudTextAccessor): Float

    protected abstract fun offset(mc: Minecraft): Int

    override val parts = listOf(
        Looks.frame(StyleProp.FRAME_WIDTH to "", StyleProp.FRAME_HEIGHT to "", StyleProp.PADDING to "3", background = Looks.CLEAR_PANEL),
        StylePart(Looks.TEXT, "Text", linkedMapOf(
            StyleProp.FONT to Looks.FONT, StyleProp.COLOR to "", StyleProp.SIZE to "9", StyleProp.SHADOW to "true", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR,
            StyleProp.SERVER_ICONS to ServerIcons.AUTO
        ))
    )

    private var text: Component? = null
    private var step = 0
    private var palette = -1

    override fun release() {
        super.release()
        text = null
    }

    /**
     * The document gets the scale of the layer as its own, so the letters stay sharp. After a build it draws once outside of the screen,
     * because only then its size is known.
     */
    override fun render(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        val source = mc.gui.hud as HudTextAccessor
        val live = read(mc, source)
        val alpha = if (live == null) 1f else alpha(source)
        val next = live ?: if (currentEditor != null) sample else return
        val fade = ceil(alpha.coerceIn(0f, 1f) * STEPS).toInt()
        if (fade == 0) return
        ServerPalette.follow(mc.level)
        val changed = step != fade || palette != ServerPalette.revision || text !== next && text != next
        text = next
        step = fade
        palette = ServerPalette.revision
        val fresh = build(changed) { content(TabLine.of(next)) }
        val document = document()
        if (fresh) VanillaHud.measure(ctx, document)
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
        div(className = "text-layer", style = look.css(Looks.FRAME) + look.centered("row") + "opacity: ${step * 100 / STEPS}%;", key = look.revision) {
            div(className = "text-line", style = (if (shadow) StyleProp.SHADOW.css("true") else "") + css) {
                for (part in line.cut(0)) span(style = part.css(color)) { serverText(part.text, smooth, shadow, look.value(Looks.TEXT, StyleProp.COLOR)) }
            }
        }
    }

    companion object {
        private const val STEPS = 10
        private const val LINE = 9f
    }
}
