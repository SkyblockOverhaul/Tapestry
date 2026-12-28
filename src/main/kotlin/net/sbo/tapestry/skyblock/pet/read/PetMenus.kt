package net.sbo.tapestry.skyblock.pet.read

import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack
import net.sbo.tapestry.skyblock.gear.EquipmentMenus
import net.sbo.tapestry.skyblock.pet.PetTracker
import net.sbo.tapestry.skyblock.pet.data.PetCatalog

/** Reads the menus of Hypixel that tell something about pets or about what changes their XP. */
internal class PetMenus(private val tracker: PetTracker) {
    /** Reads the slots of the menu without those of the player. */
    fun read(title: String, menu: AbstractContainerMenu) {
        val size = menu.slots.size - INVENTORY
        fun stack(slot: Int): ItemStack = if (slot < size) menu.slots[slot].item else ItemStack.EMPTY
        fun each(action: (ItemStack) -> Unit) {
            for (i in 0 until size) menu.slots[i].item.takeUnless { it.isEmpty }?.let(action)
        }
        when {
            isPets(title) -> {
                for (i in FIRST..minOf(LAST, size - 1)) if (isPetSlot(i)) PetStacks.pet(stack(i))?.let { pet -> tracker.exact(pet, pet.uuid != null && pet.uuid == tracker.current?.uuid || active(stack(i))) }
                selected(stack(PETS_CURRENT))
            }
            title == "SkyBlock Menu" -> selected(stack(MENU_CURRENT))
            EquipmentMenus.isStats(title) -> PetStacks.pet(stack(STATS_CURRENT))?.let { tracker.exact(it, true) }
            title == "Exp Sharing" -> if (!stack(SHARE_FIRST).isEmpty) share((SHARE_FIRST..SHARE_LAST).map(::stack))
            title == "Your Skills" -> each { stack -> PetTexts.taming(Tinted.of(stack.hoverName).text)?.let(tracker::taming) }
            title.startsWith("Attribute Menu") || title == "Hunting Box" -> each(::attribute)
            title.startsWith("Accessory Bag") -> each(::crest)
        }
    }

    private fun active(stack: ItemStack) = PetStacks.lore(stack).any { "Click to despawn" in it.text }

    private fun selected(stack: ItemStack) {
        if (stack.isEmpty) return
        PetStacks.pet(stack)?.let { return tracker.exact(it, true) }
        val lore = PetStacks.lore(stack).map(Tinted::trimmed)
        val read = lore.firstNotNullOfOrNull(PetTexts::selected) ?: return
        if (read.name == "None") return tracker.none()
        val level = lore.firstNotNullOfOrNull { PetTexts.levelBefore(it.text) }
            ?: if (lore.any { it.text == "MAX LEVEL" }) PetCatalog.kind(read.id).maxLevel else return
        val xp = lore.firstNotNullOfOrNull { PetTexts.menuXp(it.text) }
        tracker.selected(PetRead(read.name, read.tier, level, read.mark), xp?.first, xp?.second != false)
    }

    private fun share(stacks: List<ItemStack>) = tracker.share(stacks.map { stack ->
        val pet = PetStacks.pet(stack)
        if (pet != null) tracker.exact(pet, false)
        pet?.uuid.orEmpty()
    })

    /** The Hunting Box names the attribute in the lore of its shard, the other menu in the name. */
    private fun attribute(stack: ItemStack) {
        val lore = PetStacks.lore(stack).map { it.text.trim() }
        val (name, level) = PetTexts.attribute(Tinted.of(stack.hoverName).text.trim())?.takeIf { PetTracker.knows(it.first) }
            ?: lore.firstNotNullOfOrNull { line -> PetTexts.attribute(line)?.takeIf { PetTracker.knows(it.first) } } ?: return
        val state = lore.firstOrNull { it.startsWith(STATE) }?.substring(STATE.length)?.trim()?.lowercase()
        tracker.attribute(name, level, state?.let { it in ON })
    }

    fun crest(stack: ItemStack) {
        if (!PetStacks.id(stack).startsWith("BEASTMASTER_CREST")) return
        PetStacks.lore(stack).firstNotNullOfOrNull { PetTexts.crest(it.text) }?.let { tracker.crest(1.0 + it / 100.0) }
    }

    companion object {
        private const val INVENTORY = 36
        private const val COLUMNS = 9
        private const val FIRST = 10
        private const val LAST = 43
        private const val PETS_CURRENT = 4
        private const val MENU_CURRENT = 30
        private const val STATS_CURRENT = 47
        private const val SHARE_FIRST = 30
        private const val SHARE_LAST = 32
        private const val STATE = "Enabled:"
        private val ON = setOf("yes", "on", "enabled")
        private val title = Regex("""(?:\(\d+/\d+\) )?Pets(?:: ".*")?(?: \(\d+/\d+\))? ?""")

        fun isPets(name: String) = title.matches(name)

        fun isPetSlot(slot: Int) = slot in FIRST..LAST && slot % COLUMNS != 0 && slot % COLUMNS != COLUMNS - 1
    }
}
