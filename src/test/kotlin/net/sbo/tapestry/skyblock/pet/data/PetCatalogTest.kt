package net.sbo.tapestry.skyblock.pet.data

import net.sbo.tapestry.skyblock.pet.view.PetProgress
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PetCatalogTest {
    @Test
    fun countsLevels() {
        val griffin = PetCatalog.kind("GRIFFIN")
        assertEquals(100, griffin.maxLevel)
        assertEquals(0L, griffin.start(PetTier.LEGENDARY, 1))
        assertEquals(25_353_230L, griffin.start(PetTier.LEGENDARY, 100))
        assertEquals(100, griffin.level(PetTier.LEGENDARY, 25_353_230.0))
        assertEquals(99, griffin.level(PetTier.LEGENDARY, 25_353_229.9))
        assertEquals(1, griffin.level(PetTier.COMMON, 99.0))
        assertEquals(2, griffin.level(PetTier.COMMON, 100.0))
        assertEquals(200, PetCatalog.kind("GOLDEN_DRAGON").maxLevel)
    }

    @Test
    fun knowsTheGrowthOfAPet() {
        val reindeer = PetCatalog.kind("REINDEER")
        assertEquals(1.0, reindeer.growth(1))
        assertEquals(50.0, reindeer.growth(50))
        assertEquals(100.0, reindeer.growth(100))
        assertEquals(2.5, PetCatalog.kind("DOLPHIN").growth(1))
        assertEquals(25.0, PetCatalog.kind("DOLPHIN").growth(100))
        assertEquals(0.0, PetCatalog.kind("GRIFFIN").growth(100))
    }

    @Test
    fun findsNames() {
        assertEquals("GRIFFIN", PetCatalog.idOf("Griffin"))
        assertEquals("GOLDEN_DRAGON", PetCatalog.idOf("Golden Dragon Egg"))
        assertEquals("NEW_PET", PetCatalog.idOf("New Pet"))
        assertEquals("New Pet", PetCatalog.kind("NEW_PET").name)
        assertEquals("FOUR_EYED_FISH", PetCatalog.itemId("\u00a75Four-Eyed Fish"))
        assertEquals("PET_ITEM_COMBAT_SKILL_BOOST_RARE", PetCatalog.itemId("\u00a79Combat Exp Boost"))
        assertNull(PetCatalog.itemId("\u00a75Nothing"))
    }

    @Test
    fun raisesTheTierWithABoost() {
        val bee = Pet("BEE", PetTier.EPIC, 0.0, PetCatalog.TIER_BOOST)
        assertEquals(PetTier.LEGENDARY, bee.shownTier)
        assertEquals(PetTier.EPIC, Pet.seen("BEE", PetTier.LEGENDARY, 0.0, PetCatalog.TIER_BOOST, null).tier)
    }

    @Test
    fun countsOnAfterTheHighestLevel() {
        val pet = Pet("GRIFFIN", PetTier.LEGENDARY, 25_353_230.0 + 1_886_700 * 4 + 100)
        assertEquals(104, PetProgress(pet, true).level)
        assertEquals(100.0, PetProgress(pet, true).xp)
        assertEquals(1_886_700L, PetProgress(pet, true).needed)
        assertEquals(100, PetProgress(pet, false).level)
        assertEquals(100.0, PetProgress(pet, false).percent)
    }
}
