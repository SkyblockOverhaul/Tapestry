package net.sbo.tapestry.skyblock.pet.xp

import net.sbo.tapestry.skyblock.Election

/** Watches which perks the mayor and the minister have, because two of them change the XP of pets. */
internal class MayorPerks(private val changed: (Set<String>) -> Unit) {
    private var seen: Election.Result? = null

    fun refresh() {
        Election.refresh()
        val result = Election.result ?: return
        if (result === seen) return
        seen = result
        changed(result.perks)
    }

    companion object {
        /** Hypixel renamed the perk, so both names count. */
        val BUFFS = setOf("Pet XP Buff", "Frenzied Growth")
        const val CARING = "Sharing is Caring"
    }
}
