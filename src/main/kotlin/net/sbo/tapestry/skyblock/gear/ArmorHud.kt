package net.sbo.tapestry.skyblock.gear

import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.style.Looks

/** The four worn armor pieces from top to bottom. */
internal class ArmorHud : GearHud("tapestry:armor", "Armor HUD", HudLayout(Anchor.LEFT, 10f, -44f), Looks.gear) {
    private val slots = arrayOfNulls<ItemStack>(ORDER.size)

    override fun clear() {
        slots.fill(null)
        super.clear()
    }

    override fun read(mc: Minecraft, player: LocalPlayer) {
        for (i in ORDER.indices) show(slots, i, player.getItemBySlot(ORDER[i]))
    }

    override fun build() = strip(slots)

    private companion object {
        val ORDER = arrayOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)
    }
}
