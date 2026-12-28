package net.sbo.tapestry.skyblock.pet.xp

import net.sbo.tapestry.skyblock.pet.data.Pet
import net.sbo.tapestry.skyblock.pet.data.PetCatalog
import net.sbo.tapestry.skyblock.pet.data.PetTier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PetXpTest {
    private val nothing = PetBoosts()

    private fun pet(id: String, item: String? = null, xp: Double = 0.0) = Pet(id, PetTier.LEGENDARY, xp, item)

    private fun rate(id: String, skill: String, item: String? = null, boost: PetBoosts = nothing) = PetXp.rate(pet(id, item), skill, boost)

    @Test
    fun addsUpAllPetGrowth() {
        assertEquals(2.30, rate("GRIFFIN", "Combat", "PET_ITEM_COMBAT_SKILL_BOOST_EPIC", PetBoosts(taming = 60, battle = 10)), 1e-9)
        assertEquals(1.855, rate("GRIFFIN", "Combat", boost = PetBoosts(taming = 60, crest = 1.005, buff = true)), 1e-9)
        assertEquals(1.6 / 3, rate("GRIFFIN", "Farming", "PET_ITEM_COMBAT_SKILL_BOOST_EPIC", PetBoosts(taming = 60, battle = 10)), 1e-9)
    }

    @Test
    fun knowsTheSkills() {
        assertEquals(1.0, rate("ARMADILLO", "Mining"), 1e-9)
        assertEquals(1.5, rate("AMMONITE", "Fishing"), 1e-9)
        assertEquals(0.5, rate("GRIFFIN", "Fishing"), 1e-9)
        assertEquals(1.0 / 3, rate("GRIFFIN", "Mining"), 1e-9)
        assertEquals(1.0 / 12, rate("GRIFFIN", "Enchanting"), 1e-9)
        for (skill in listOf("Taming", "Carpentry", "Runecrafting", "Social", "Dungeoneering", "Catacombs")) assertEquals(0.0, rate("GRIFFIN", skill))
        assertEquals(0.0, rate("NEW_PET", "Combat"))
    }

    @Test
    fun knowsTheItems() {
        val items = mapOf(
            "PET_ITEM_ALL_SKILLS_BOOST_COMMON" to 1.1, "ALL_SKILLS_SUPER_BOOST" to 1.2, "CRETAN_URN" to 1.3, "HEPHAESTUS_URN" to 1.6,
            "PET_ITEM_COMBAT_SKILL_BOOST_COMMON" to 1.15, "PET_ITEM_COMBAT_SKILL_BOOST_UNCOMMON" to 1.3, "PET_ITEM_COMBAT_SKILL_BOOST_RARE" to 1.45,
            "PET_ITEM_MINING_SKILL_BOOST_RARE" to 1.0, "FOUR_EYED_FISH" to 1.0
        )
        for ((item, expected) in items) assertEquals(expected, rate("GRIFFIN", "Combat", item), 1e-9, item)
    }

    @Test
    fun countsTheGrowthOfThePet() {
        assertEquals(1.5 * 1.01, rate("REINDEER", "Fishing"), 1e-9)
        assertEquals(1.5 * 2.0, PetXp.rate(pet("REINDEER", xp = 30_000_000.0), "Fishing", nothing), 1e-9)
    }

    @Test
    fun sharesWithoutTheFactorOfTheSkill() {
        val boost = PetBoosts(taming = 50, share = 10, caring = true)
        assertEquals(0.45, PetXp.shared(pet("AMMONITE", PetCatalog.EXP_SHARE), "Fishing", boost), 1e-9)
        assertEquals(0.1, PetXp.shared(pet("ARMADILLO"), "Mining", PetBoosts(taming = 50)), 1e-9)
        assertEquals(0.1 / 3, PetXp.shared(pet("GRIFFIN"), "Mining", PetBoosts(taming = 50)), 1e-9)
    }
}
