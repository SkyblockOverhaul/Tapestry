package net.sbo.tapestry.vanilla

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.item

/**
 * The custom hotbar: nine slots and the offhand as one WeaveUI document. Counts, durability and cooldowns draw live from the stacks, so they
 * need no rebuild.
 */
internal object Hotbar : DocumentLayer(emptyList()) {
    private const val SLOT_COUNT = 9
    private const val DEFAULT_SLOT = 20
    private const val ITEM_INSET = 4
    private const val SLOT_COLOR = "#ffffff14"
    private const val SELECTED_COLOR = "#ffffffff"

    override val parts = listOf(
        Looks.frame(
            StyleProp.DIRECTION to "horizontal", StyleProp.OFFHAND to "true", StyleProp.PADDING to "1", StyleProp.GAP to "1",
            titles = mapOf(StyleProp.GAP to "Spacing")
        ),
        StylePart(Looks.SLOTS, "Slots", linkedMapOf(
            StyleProp.SLOT_SIZE to DEFAULT_SLOT.toString(), StyleProp.SELECTED to SELECTED_COLOR, StyleProp.BACKGROUND to SLOT_COLOR,
            StyleProp.RADIUS to "3", StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to Looks.OUTLINE,
            StyleProp.IMAGE to "", StyleProp.SMOOTH to "false"
        ))
    )

    private val stacks = arrayOfNulls<ItemStack>(SLOT_COUNT + 1)
    private var selected = -1
    private var offhandLeft = true
    override val layer get() = VanillaHud.hotbar

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customHotbar = on)

    override fun switched(settings: EditorSettings) = settings.customHotbar

    override fun release() {
        super.release()
        stacks.fill(null)
        selected = -1
        expectedWidth = 0f
        expectedHeight = 0f
    }

    override fun render(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        if (player.isSpectator) return
        val inventory = player.inventory
        var changed = false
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
        drawCentered(ctx, build(changed) { content() }, null)
    }

    /** The selected slot gets a ring. Every other one keeps the same room free with a transparent border. */
    private fun NodeBuilder.content() {
        val vertical = look.value(Looks.FRAME, StyleProp.DIRECTION) == "vertical"
        val size = look.length(Looks.SLOTS, StyleProp.SLOT_SIZE) ?: DEFAULT_SLOT
        val gap = look.length(Looks.FRAME, StyleProp.GAP) ?: 1
        val padding = look.length(Looks.FRAME, StyleProp.PADDING) ?: 1
        val frameBorder = look.length(Looks.FRAME, StyleProp.BORDER_WIDTH) ?: 0
        val offhand = look.value(Looks.FRAME, StyleProp.OFFHAND) != "false" && stacks[SLOT_COUNT] != null
        val count = SLOT_COUNT + if (offhand) 1 else 0
        val mainSpan = (count * size + (count - 1) * gap + (padding + frameBorder) * 2).toFloat()
        val crossSpan = (size + (padding + frameBorder) * 2).toFloat()
        expectedWidth = if (vertical) crossSpan else mainSpan
        expectedHeight = if (vertical) mainSpan else crossSpan
        val itemSize = (size - ITEM_INSET).coerceAtLeast(StyleProp.SLOT_SIZE.min - ITEM_INSET)
        val border = look.length(Looks.SLOTS, StyleProp.BORDER_WIDTH) ?: 0
        val ring = maxOf(1, border)
        val selectedColor = StyleProp.rgba(look.color(Looks.SLOTS, StyleProp.SELECTED) ?: SELECTED_COLOR)
        val base = "width: ${size}px; height: ${size}px; display: flex; align-items: center; justify-content: center; " +
            "box-sizing: border-box; flex-shrink: 0; border-radius: 3px; background-color: ${StyleProp.rgba(SLOT_COLOR)}; " + look.css(Looks.SLOTS)
        val plain = if (border == 0) " border: ${ring}px solid transparent;" else ""
        val marked = " border: ${ring}px solid $selectedColor;"
        val direction = if (vertical) "column" else "row"
        val frameCss = "display: flex; flex-direction: $direction; align-items: center; padding: ${padding}px; gap: ${gap}px; " +
            "border-radius: 4px; background-color: ${StyleProp.rgba(Looks.PANEL)}; " + look.css(Looks.FRAME)
        val itemStyle = "width: ${itemSize}px; height: ${itemSize}px;"
        div(style = frameCss) {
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
}
