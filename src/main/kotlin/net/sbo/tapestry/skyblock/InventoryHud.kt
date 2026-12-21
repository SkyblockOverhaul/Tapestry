package net.sbo.tapestry.skyblock

import net.minecraft.client.Minecraft
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.Anchor
import net.sbo.tapestry.api.ElementStyle
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.StyleProp
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.item

/**
 * The three storage rows without armor or hotbar. Tick checks stack identity and empty transitions.
 * WeaveUI reads counts and durability from live stacks. Unchanged frames draw only the cached document.
 */
internal class InventoryHud {
    val element = SkyBlockElement("tapestry:inventory", "Inventory HUD", HudLayout(Anchor.BOTTOM, -97f, -136f), Looks.inventory)
    private val slots = arrayOfNulls<ItemStack>(ROWS * COLUMNS)
    private var dirty = true

    fun configure(style: ElementStyle) {
        if (element.look.update(style)) dirty = true
    }

    fun clear() {
        slots.fill(null)
        dirty = true
        element.clear()
    }

    fun refresh(mc: Minecraft) {
        val player = mc.player
        if (player == null || player.isSpectator) {
            if (element.present) clear()
            return
        }
        val inventory = player.inventory
        for (i in slots.indices) {
            val stack = inventory.getItem(COLUMNS + i)
            val shown = if (stack.isEmpty) null else stack
            if (slots[i] !== shown) {
                slots[i] = shown
                dirty = true
            }
        }
        if (!dirty) return
        dirty = false
        val look = element.look
        val size = look.value("slots", StyleProp.SLOT_SIZE)?.toIntOrNull()?.coerceIn(StyleProp.SLOT_SIZE.min, StyleProp.SLOT_SIZE.max) ?: 20
        val gap = look.value(Looks.FRAME, StyleProp.GAP)?.toIntOrNull()?.coerceIn(0, StyleProp.GAP.max) ?: 1
        val rowCss = "display: flex; flex-direction: row; gap: ${gap}px;"
        val slotCss = "width: ${size}px; height: ${size}px; " + look.css("slots")
        val itemCss = "width: ${size - 4}px; height: ${size - 4}px;"
        element.update {
            div(className = "inventory-hud", style = look.css(Looks.FRAME), key = look.revision) {
                repeat(ROWS) { row ->
                    div(style = rowCss, key = row) {
                        repeat(COLUMNS) { column ->
                            val index = row * COLUMNS + column
                            div(className = "inventory-slot", style = slotCss, key = index) {
                                slots[index]?.let { item(it, style = itemCss) }
                            }
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val ROWS = 3
        const val COLUMNS = 9
    }
}
