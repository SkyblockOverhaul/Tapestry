package net.sbo.tapestry.skyblock.gear

import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.item

/**
 * A HUD element with a box per item. Every tick a subclass compares its items in [read]. Only a changed item or style calls [build],
 * so an unchanged frame draws the cached document.
 */
internal abstract class GearHud(id: String, label: String, initial: HudLayout, parts: List<StylePart>) {
    val element = WeaveUIElement(id, label, initial, parts)
    protected var dirty = true

    fun configure(style: ElementStyle) {
        if (element.look.update(style)) dirty = true
    }

    open fun clear() {
        dirty = true
        element.clear()
    }

    fun refresh(mc: Minecraft) {
        val player = mc.player
        if (player == null || player.isSpectator) {
            if (element.present) clear()
            return
        }
        read(mc, player)
        if (element.look.advance()) dirty = true
        if (!dirty) return
        dirty = false
        build()
    }

    protected abstract fun read(mc: Minecraft, player: LocalPlayer)

    protected abstract fun build()

    /** Compares only the object. Counts and durability need no check because WeaveUI reads them from the live stack. */
    protected fun show(slots: Array<ItemStack?>, index: Int, stack: ItemStack) {
        val shown = if (stack.isEmpty) null else stack
        if (slots[index] !== shown) {
            slots[index] = shown
            dirty = true
        }
    }

    protected fun strip(slots: Array<ItemStack?>) {
        val look = element.look
        val horizontal = look.value(Looks.FRAME, StyleProp.DIRECTION) == "horizontal"
        val direction = if (horizontal) "row" else "column"
        val size = slotSize()
        val gap = slotGap()
        val frameCss = "display: flex; flex-direction: $direction; gap: ${gap}px; " + look.css(Looks.FRAME) + look.centered(direction)
        val slotCss = slotCss(size)
        val itemCss = itemCss(size)
        element.update {
            div(className = "inventory-hud", style = frameCss, key = look.revision) {
                for (i in slots.indices) slot(slots, i, slotCss, itemCss)
            }
        }
    }

    protected fun NodeBuilder.slot(slots: Array<ItemStack?>, index: Int, slotCss: String, itemCss: String) {
        div(className = "inventory-slot", style = slotCss, key = index) {
            slots[index]?.let { item(it, style = itemCss) }
        }
    }

    protected fun slotSize() =
        element.look.length(Looks.SLOTS, StyleProp.SLOT_SIZE) ?: DEFAULT_SIZE

    protected fun slotGap() = element.look.length(Looks.FRAME, StyleProp.GAP) ?: DEFAULT_GAP

    protected fun slotCss(size: Int) = "width: ${size}px; height: ${size}px; " + element.look.css(Looks.SLOTS)

    protected fun itemCss(size: Int) = "width: ${size - 4}px; height: ${size - 4}px;"

    private companion object {
        const val DEFAULT_SIZE = 20
        const val DEFAULT_GAP = 1
    }
}
