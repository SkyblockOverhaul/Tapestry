package net.sbo.tapestry.vanilla

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.StylePart
import net.sbo.tapestry.api.StyleProp
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.item
import net.sbo.weaveui.fabric.WeaveUIHud

/**
 * The custom hotbar: nine slots and the offhand as one WeaveUI document.
 * The document is built again only when the style, the selected slot or a stack object changes.
 * Counts, durability and cooldowns draw live from the stacks, so they need no rebuild.
 * It sits bottom centered like vanilla. Moving and scaling go through the hotbar layer as before.
 */
internal object Hotbar : LayerReplacement {
    const val FRAME = "frame"
    const val SLOTS = "slots"

    private const val SLOT_COUNT = 9
    private const val DEFAULT_SLOT = 20
    private const val ITEM_INSET = 4
    private const val PANEL = "#0e0e10c7"
    private const val SLOT_COLOR = "#ffffff14"
    private const val SELECTED_COLOR = "#ffffffff"

    override val parts = listOf(
        StylePart(FRAME, "Frame", linkedMapOf(
            StyleProp.DIRECTION to "horizontal", StyleProp.OFFHAND to "true", StyleProp.PADDING to "1", StyleProp.GAP to "1",
            StyleProp.RADIUS to "4", StyleProp.BACKGROUND to PANEL, StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to "#ffffff59",
            StyleProp.IMAGE to "", StyleProp.IMAGE_MODE to "stretch", StyleProp.IMAGE_X to StyleProp.CENTER.toString(),
            StyleProp.IMAGE_Y to StyleProp.CENTER.toString(), StyleProp.SLICE to StyleProp.DEFAULT_SLICE.toString(),
            StyleProp.EDGE to "", StyleProp.SLICE_FILL to "true", StyleProp.SMOOTH to "false"
        ), mapOf(StyleProp.GAP to "Spacing")),
        StylePart(SLOTS, "Slots", linkedMapOf(
            StyleProp.SLOT_SIZE to DEFAULT_SLOT.toString(), StyleProp.SELECTED to SELECTED_COLOR, StyleProp.BACKGROUND to SLOT_COLOR,
            StyleProp.RADIUS to "3", StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to "#ffffff59",
            StyleProp.IMAGE to "", StyleProp.SMOOTH to "false"
        ))
    )

    override var enabled = false
        private set
    private var frame: Map<String, String>? = null
    private var slots: Map<String, String>? = null
    private var hud: WeaveUIHud? = null
    private var built = false
    private val stacks = arrayOfNulls<ItemStack>(SLOT_COUNT + 1)
    private var selected = -1
    private var offhandLeft = true
    private var expectedWidth = 0f
    private var expectedHeight = 0f

    /** Drawn by the hotbar layer in place of vanilla. Allocated once. */
    val element = HudElement { ctx, _ -> draw(ctx) }

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customHotbar = on)

    override fun configure(settings: EditorSettings) {
        enabled = settings.customHotbar
        val style = settings.styles[VanillaHud.hotbar.id]
        val nextFrame = style?.get(FRAME)
        val nextSlots = style?.get(SLOTS)
        if (nextFrame != frame || nextSlots != slots) {
            frame = nextFrame
            slots = nextSlots
            built = false
        }
        if (!enabled) release()
    }

    override fun release() {
        hud?.unmount()
        hud = null
        built = false
        stacks.fill(null)
        selected = -1
        expectedWidth = 0f
        expectedHeight = 0f
    }

    private fun draw(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        if (player.isSpectator) return
        val inventory = player.inventory
        var changed = !built
        for (i in 0 until SLOT_COUNT) {
            val stack = inventory.getItem(i)
            val shown = if (stack.isEmpty) null else stack
            if (stacks[i] !== shown) {
                stacks[i] = shown
                changed = true
            }
        }
        val offhand = player.offhandItem
        val shownOffhand = if (offhand.isEmpty) null else offhand
        if (stacks[SLOT_COUNT] !== shownOffhand) {
            stacks[SLOT_COUNT] = shownOffhand
            changed = true
        }
        if (selected != inventory.selectedSlot) {
            selected = inventory.selectedSlot
            changed = true
        }
        val left = player.mainArm == HumanoidArm.RIGHT
        if (offhandLeft != left) {
            offhandLeft = left
            changed = true
        }
        val document = hud ?: WeaveUIHud().also { hud = it }
        if (changed) {
            built = true
            document.render { content() }
        }
        val w = if (!changed && document.width > 0f) document.width else expectedWidth
        val h = if (!changed && document.height > 0f) document.height else expectedHeight
        val x = (ctx.guiWidth() / 2f - w / 2f).toInt().toFloat()
        val y = ctx.guiHeight() - h
        document.draw(ctx, x, y)
        VanillaHud.cover(ctx, x, y, w, h)
    }

    private fun number(values: Map<String, String>?, prop: StyleProp, fallback: Int) =
        values?.get(prop.key)?.toIntOrNull()?.coerceIn(prop.min, prop.max) ?: fallback

    private fun NodeBuilder.content() {
        val frameValues = frame.orEmpty()
        val slotValues = slots.orEmpty()
        val vertical = frameValues[StyleProp.DIRECTION.key] == "vertical"
        val size = number(slotValues, StyleProp.SLOT_SIZE, DEFAULT_SLOT)
        val gap = number(frameValues, StyleProp.GAP, 1)
        val padding = number(frameValues, StyleProp.PADDING, 1)
        val frameBorder = number(frameValues, StyleProp.BORDER_WIDTH, 0)
        val offhand = frameValues[StyleProp.OFFHAND.key] != "false" && stacks[SLOT_COUNT] != null
        val count = SLOT_COUNT + if (offhand) 1 else 0
        val mainSpan = (count * size + (count - 1) * gap + (padding + frameBorder) * 2).toFloat()
        val crossSpan = (size + (padding + frameBorder) * 2).toFloat()
        expectedWidth = if (vertical) crossSpan else mainSpan
        expectedHeight = if (vertical) mainSpan else crossSpan
        val itemSize = (size - ITEM_INSET).coerceAtLeast(StyleProp.SLOT_SIZE.min - ITEM_INSET)
        val border = number(slotValues, StyleProp.BORDER_WIDTH, 0)
        val ring = maxOf(1, border)
        val selectedColor = slotValues[StyleProp.SELECTED.key]?.let(StyleProp::rgba) ?: StyleProp.rgba(SELECTED_COLOR)
        val slotCss = StyleProp.css(slotValues + defaults(slotValues))
        val base = "width: ${size}px; height: ${size}px; display: flex; align-items: center; justify-content: center; " +
            "box-sizing: border-box; flex-shrink: 0; $slotCss"
        val plain = if (border == 0) " border: ${ring}px solid transparent;" else ""
        val marked = " border: ${ring}px solid $selectedColor;"
        val direction = if (vertical) "column" else "row"
        val frameCss = StyleProp.css(frameValues + frameDefaults(frameValues))
        val itemStyle = "width: ${itemSize}px; height: ${itemSize}px;"
        div(style = "display: flex; flex-direction: $direction; align-items: center; $frameCss") {
            fun slot(index: Int, highlight: Boolean) {
                div(style = base + if (highlight) marked else plain, key = index) {
                    stacks[index]?.let { item(it, style = itemStyle) }
                }
            }
            if (offhand && offhandLeft) slot(SLOT_COUNT, false)
            for (i in 0 until SLOT_COUNT) slot(i, i == selected)
            if (offhand && !offhandLeft) slot(SLOT_COUNT, false)
        }
    }

    /** Unset values that differ from the plain CSS default, like the slot background and corners. */
    private fun defaults(values: Map<String, String>) = buildMap {
        if (StyleProp.BACKGROUND.key !in values) put(StyleProp.BACKGROUND.key, SLOT_COLOR)
        if (StyleProp.RADIUS.key !in values) put(StyleProp.RADIUS.key, "3")
    }

    private fun frameDefaults(values: Map<String, String>) = buildMap {
        if (StyleProp.BACKGROUND.key !in values) put(StyleProp.BACKGROUND.key, PANEL)
        if (StyleProp.PADDING.key !in values) put(StyleProp.PADDING.key, "1")
        if (StyleProp.GAP.key !in values) put(StyleProp.GAP.key, "1")
        if (StyleProp.RADIUS.key !in values) put(StyleProp.RADIUS.key, "4")
    }
}
