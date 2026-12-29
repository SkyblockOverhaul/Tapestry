package net.sbo.tapestry.skyblock.gear

import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.div

/** The three storage rows without armor or hotbar. */
internal class InventoryHud : GearHud("tapestry:inventory", "Inventory HUD", HudLayout(Anchor.BOTTOM, -97f, -170f), Looks.inventory) {
    private val slots = arrayOfNulls<ItemStack>(ROWS * COLUMNS)

    override fun clear() {
        slots.fill(null)
        super.clear()
    }

    override fun read(mc: Minecraft, player: LocalPlayer) {
        val inventory = player.inventory
        for (i in slots.indices) show(slots, i, inventory.getItem(COLUMNS + i))
    }

    override fun build() {
        val look = element.look
        val size = slotSize()
        val gap = slotGap()
        val rowCss = "display: flex; flex-direction: row; gap: ${gap}px;"
        val slotCss = slotCss(size)
        val itemCss = itemCss(size)
        element.update {
            div(className = "inventory-hud", style = look.css(Looks.FRAME) + look.centered("column"), key = look.revision) {
                repeat(ROWS) { row ->
                    div(style = rowCss, key = row) {
                        repeat(COLUMNS) { column -> slot(slots, row * COLUMNS + column, slotCss, itemCss) }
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
