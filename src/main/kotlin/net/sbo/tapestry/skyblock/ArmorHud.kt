package net.sbo.tapestry.skyblock

import net.minecraft.client.Minecraft
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.Anchor
import net.sbo.tapestry.api.ElementStyle
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.StyleProp
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.item

/**
 * Displays the four equipped armor pieces (helmet, chestplate, leggings, boots).
 * Tick compares stack identity only. Unchanged frames draw only the cached WeaveUI document.
 */
internal class ArmorHud {
    val element = SkyBlockElement("tapestry:armor", "Armor HUD", HudLayout(Anchor.LEFT, 10f, -44f), Looks.gear)
    private val slots = arrayOfNulls<ItemStack>(ORDER.size)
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
        for (i in ORDER.indices) {
            val stack = player.getItemBySlot(ORDER[i])
            val shown = if (stack.isEmpty) null else stack
            if (slots[i] !== shown) {
                slots[i] = shown
                dirty = true
            }
        }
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
                for (i in ORDER.indices) {
                    div(className = "inventory-slot", style = slotCss, key = i) {
                        slots[i]?.let { item(it, style = itemCss) }
                    }
                }
            }
        }
    }

    private companion object {
        val ORDER = arrayOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)
    }
}
