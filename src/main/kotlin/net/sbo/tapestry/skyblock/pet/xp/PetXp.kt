package net.sbo.tapestry.skyblock.pet.xp

import net.sbo.tapestry.skyblock.pet.data.Pet
import net.sbo.tapestry.skyblock.pet.data.PetCatalog

/** How much pet XP one point of skill XP gives. Every boost is a part of the stat Pet Growth and one point of it gives one percent more. */
internal object PetXp {
    const val COMBAT = "Combat"
    private const val FISHING = "Fishing"
    private const val ALL = "All"
    private const val PERCENT = 100.0
    private const val DIANA = 25.0
    private val nothing = setOf("Taming", "Carpentry", "Runecrafting", "Social", "Dungeoneering", "Catacombs")
    private val magic = setOf("Enchanting", "Alchemy")
    private val items = mapOf(
        "PET_ITEM_ALL_SKILLS_BOOST_COMMON" to 10.0, "ALL_SKILLS_SUPER_BOOST" to 20.0, "CRETAN_URN" to 30.0, "HEPHAESTUS_URN" to 60.0
    )
    private val boosts = mapOf("COMMON" to 15.0, "UNCOMMON" to 30.0, "RARE" to 45.0, "EPIC" to 60.0)

    fun rate(pet: Pet, skill: String, boost: PetBoosts) =
        (if (skill == FISHING) 1.5 else 1.0) * match(pet.kind.skill, skill) * (1.0 + growth(pet, skill, boost) / PERCENT)

    /** The part of the XP of the active pet that [pet] gets from an Exp Share slot. That XP already has the factor of the skill in it. */
    fun shared(pet: Pet, skill: String, boost: PetBoosts): Double {
        val item = if (pet.item == PetCatalog.EXP_SHARE) 0.15 else 0.0
        return match(pet.kind.skill, skill) * (boost.taming * 0.002 + boost.share / PERCENT + item + if (boost.caring) 0.1 else 0.0)
    }

    private fun match(own: String?, skill: String) = when {
        own == null || skill in nothing -> 0.0
        own == ALL || own == skill -> 1.0
        skill in magic -> 1.0 / 12
        else -> 1.0 / 3
    }

    private fun growth(pet: Pet, skill: String, boost: PetBoosts) =
        boost.taming + (if (skill == COMBAT) boost.battle else 0) + (boost.crest - 1.0) * PERCENT + (if (boost.buff) DIANA else 0.0) +
            item(pet.item, skill) + pet.kind.growth(pet.level)

    private fun item(id: String?, skill: String) =
        if (id == null) 0.0 else items[id] ?: boosts[id.substringAfter("PET_ITEM_${skill.uppercase()}_SKILL_BOOST_", "")] ?: 0.0
}
