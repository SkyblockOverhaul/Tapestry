package net.sbo.tapestry.skyblock

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.Anchor
import net.sbo.tapestry.api.ElementStyle
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.StyleProp
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.item

/**
 * Displays the four SkyBlock equipment slots (necklace, cloak, belt, gloves).
 * Caches item stacks when the player opens the Equipment menu, checking stateId once per change.
 * Unchanged ticks and frames do zero allocations.
 */
internal class EquipmentHud {
    val element = SkyBlockElement("tapestry:equipment", "Equipment HUD", HudLayout(Anchor.LEFT, 36f, -44f), Looks.gear)
    private var lastMenu: AbstractContainerMenu? = null
    private var lastState = -1
    private var dirty = true

    fun configure(style: ElementStyle) {
        if (element.look.update(style)) dirty = true
    }

    fun clear() {
        lastMenu = null
        lastState = -1
        dirty = true
        element.clear()
    }

    fun refresh(mc: Minecraft) {
        val player = mc.player
        if (player == null || player.isSpectator) {
            if (element.present) clear()
            return
        }
        scanMenu(mc)
        if (!dirty) return
        dirty = false
        val look = element.look
        val horizontal = look.value(Looks.FRAME, StyleProp.DIRECTION) == "horizontal"
        val direction = if (horizontal) "row" else "column"
        val size = look.value("slots", StyleProp.SLOT_SIZE)?.toIntOrNull()?.coerceIn(StyleProp.SLOT_SIZE.min, StyleProp.SLOT_SIZE.max) ?: 20
        val gap = look.value(Looks.FRAME, StyleProp.GAP)?.toIntOrNull()?.coerceIn(0, StyleProp.GAP.max) ?: 1
        val frameCss = "display: flex; flex-direction: $direction; gap: ${gap}px; " + look.css(Looks.FRAME)
        val slotCss = "width: ${size}px; height: ${size}px; " + look.css("slots")
        val itemCss = "width: ${size - 4}px; height: ${size - 4}px;"
        element.update {
            div(className = "inventory-hud", style = frameCss, key = look.revision) {
                for (i in MENU_SLOTS.indices) {
                    div(className = "inventory-slot", style = slotCss, key = i) {
                        cached[i]?.let { item(it, style = itemCss) }
                    }
                }
            }
        }
    }

    private fun scanMenu(mc: Minecraft) {
        val screen = mc.gui.screen() as? AbstractContainerScreen<*>
        if (screen == null) {
            lastMenu = null
            lastState = -1
            return
        }
        val menu = screen.menu
        if (menu === lastMenu && menu.stateId == lastState) return
        lastMenu = menu
        lastState = menu.stateId
        if (!screen.title.string.contains("Equipment", true)) return
        if (menu.slots.size <= MENU_SLOTS[MENU_SLOTS.lastIndex]) return
        for (i in MENU_SLOTS.indices) {
            val stack = menu.slots[MENU_SLOTS[i]].item
            val emptyPlaceholder = stack.isEmpty || stack.hoverName.string.contains("Empty Equipment", true)
            val next = if (emptyPlaceholder) null else stack.copy()
            val prev = cached[i]
            val same = prev == null && next == null || prev != null && next != null && ItemStack.matches(prev, next)
            if (!same) {
                cached[i] = next
                dirty = true
            }
        }
    }

    companion object {
        private val MENU_SLOTS = intArrayOf(10, 19, 28, 37)
        private val cached = arrayOfNulls<ItemStack>(MENU_SLOTS.size)

        /** Clears session equipment cache when leaving SkyBlock or disconnecting. */
        fun resetSession() {
            cached.fill(null)
        }
    }
}
