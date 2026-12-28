package net.sbo.tapestry.skyblock.gear

import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.skyblock.MenuWatch
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.style.Looks

/**
 * The four SkyBlock equipment slots: necklace, cloak, belt and gloves. Hypixel shows them only in the menus of [EquipmentMenus],
 * so [EquipmentStore] remembers them. A menu is read only when it opens or its content changed.
 */
internal class EquipmentHud : GearHud("tapestry:equipment", "Equipment HUD", HudLayout(Anchor.LEFT, 36f, -44f), Looks.gear) {
    private val watch = MenuWatch()
    private var wornSeen = false

    override fun clear() {
        watch.forget()
        super.clear()
    }

    override fun read(mc: Minecraft, player: LocalPlayer) {
        if (EquipmentStore.ensureLoaded(mc)) dirty = true
        if (EquipmentStore.enter(AreaRules.current)) dirty = true
        scanMenu(mc)
    }

    override fun build() = strip(EquipmentStore.pieces)

    /**
     * Reads the worn pieces from `/stats` and from the sets of `/equipment`. A menu without any item in the slots has not received
     * its content yet, so it never clears the saved pieces. Neither does a page of sets without the worn one.
     */
    private fun scanMenu(mc: Minecraft) {
        val screen = watch.next(mc) ?: return
        if (watch.opened) wornSeen = false
        val menu = screen.menu
        val title = LineFormat.stripFormatting(screen.title.string)
        val sets = EquipmentMenus.isSets(title)
        if (!sets && !EquipmentMenus.isStats(title)) return
        if (menu.slots.size < EquipmentMenus.MIN_SLOTS) return
        val worn = if (sets) EquipmentMenus.wornSet { id(menu.slots[it].item) } else -1
        if (worn >= 0) wornSeen = true
        else if (sets && (!wornSeen || !EquipmentMenus.loaded { id(menu.slots[it].item) })) return
        val slots = if (sets) EquipmentMenus.setSlots(worn) else EquipmentMenus.STATS
        if (!sets && slots.all { menu.slots[it].item.isEmpty }) {
            watch.forget()
            return
        }
        if (takePieces(menu, slots)) {
            dirty = true
            EquipmentStore.save(mc)
        }
    }

    /** Returns true when any piece changed. A negative entry in [slots] means that piece is not worn. */
    private fun takePieces(menu: AbstractContainerMenu, slots: IntArray): Boolean {
        val cached = EquipmentStore.pieces
        var changed = false
        for (i in slots.indices) {
            val stack = if (slots[i] < 0) ItemStack.EMPTY else menu.slots[slots[i]].item
            val placeholder = stack.isEmpty || EquipmentMenus.placeholder(id(stack), stack.hoverName.string)
            val next = if (placeholder) null else stack.copy()
            val prev = cached[i]
            val same = prev == null && next == null || prev != null && next != null && ItemStack.matches(prev, next)
            if (!same) {
                cached[i] = next
                changed = true
            }
        }
        return changed
    }

    private companion object {
        fun id(stack: ItemStack) = BuiltInRegistries.ITEM.getKey(stack.item).path
    }
}
