package net.sbo.tapestry.skyblock.pet.read

import net.sbo.tapestry.skyblock.pet.data.PetTier
import net.sbo.tapestry.skyblock.pet.xp.MayorPerks
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PetTextsTest {
    @Test
    fun readsNamesWithTheirColors() {
        val read = checkNotNull(PetTexts.listed(Tinted.of("\u00a77[Lvl 87] \u00a76Griffin\u00a7d \u2726")))
        assertEquals("Griffin", read.name)
        assertEquals(PetTier.LEGENDARY, read.tier)
        assertEquals(87, read.level)
        assertEquals("d", read.mark)
        assertNull(PetTexts.listed(Tinted.of("[Lvl 1] \u00a7fBee"))?.mark)
    }

    @Test
    fun readsChat() {
        val swap = checkNotNull(PetTexts.autopet(Tinted.of("\u00a7cAutopet \u00a7eequipped your \u00a77[Lvl 100] \u00a75Blue Whale\u00a7e! \u00a7a\u00a7lVIEW RULE")))
        assertEquals("Blue Whale" to PetTier.EPIC, swap.name to swap.tier)
        assertEquals("Bee", PetTexts.summoned(Tinted.of("\u00a7aYou summoned your \u00a7r\u00a76Bee\u00a7r\u00a7a!"))?.name)
        assertEquals(88, PetTexts.levelUp(Tinted.of("\u00a7aYour \u00a76Griffin \u00a7aleveled up to level \u00a79 88\u00a7a!".replace("9 8", "98")))?.level)
        assertEquals("\u00a75Four-Eyed Fish", PetTexts.holding(Tinted.of("\u00a7aYour pet is now holding \u00a7r\u00a75Four-Eyed Fish\u00a7r\u00a7a."))?.coded())
        assertEquals("Combat" to 500.0, PetTexts.bonus("RARE! +500 Combat XP gift with Someone!")?.let { it.skill to it.amount })
        assertEquals("Battle Experience" to 5, PetTexts.upgraded("+2 Battle Experience Attribute (Level 5) - 3 more to upgrade!"))
        assertEquals("Why Not More" to 10, PetTexts.upgraded("+2 Why Not More Attribute (Level 10) MAXED"))
        assertEquals("Why Not More" to false, PetTexts.switched("Why Not More is now disabled!"))
    }

    @Test
    fun readsNumbers() {
        assertEquals("1,234.5", PetTexts.tabXp("1,234.5/5.6k XP (22%)"))
        assertEquals("1,234", PetTexts.tabXp("+1,234 XP"))
        assertEquals(5600.0, PetTexts.number("5.6k"))
        assertEquals("1,234" to true, PetTexts.menuXp("-------- 1,234/5.6k"))
        assertEquals("25,400,000" to false, PetTexts.menuXp("\u25b8 25,400,000 XP"))
        assertEquals(60, PetTexts.taming("Taming 60: MAX"))
        assertEquals(60, PetTexts.taming(" Taming LIX\u279cLX"))
        assertEquals(49, PetTexts.level("XLIX"))
    }

    @Test
    fun readsTheCrest() {
        assertEquals(0.5, PetTexts.crest("Pet Exp Boost: +0.5%"))
        assertEquals(0.5, PetTexts.crest(" Pet Growth: +0.5"))
        assertEquals(5.0, PetTexts.crest("Pet Growth: +5 (Kills)"))
        assertNull(PetTexts.crest("Pet Luck: +5"))
    }

    @Test
    fun readsMayorPerks() {
        val answer = """{"mayor":{"name":"Diana","perks":[{"name":"Pet XP Buff"}],"minister":{"name":"Aatrox","perk":{"name":"SLASHED Pricing"}}}}"""
        assertEquals(setOf("Pet XP Buff", "SLASHED Pricing"), MayorPerks.parse(answer))
        assertEquals(emptySet<String>(), MayorPerks.parse("{}"))
    }

    @Test
    fun readsSkinsWithTheOverflowLevel() {
        for (name in listOf("\u00a77[Lvl 200] \u00a78[\u00a76335\u00a78\u00a74\u2726\u00a78] \u00a76Golden Dragon", "[Lvl 200] \u00a76[1,122\u2726] Golden Dragon")) {
            val read = checkNotNull(PetTexts.listed(Tinted.of(name)))
            assertEquals("Golden Dragon", read.name)
            assertEquals(PetTier.LEGENDARY, read.tier)
            assertEquals(200, read.level)
        }
        val swap = PetTexts.autopet(Tinted.of("\u00a7cAutopet \u00a7eequipped your \u00a77[Lvl 200] \u00a78[\u00a76335\u00a78\u00a74\u2726\u00a78] \u00a76Golden Dragon\u00a7e! \u00a7a\u00a7lVIEW RULE"))
        assertEquals("Golden Dragon" to "4", swap?.name to swap?.mark)
    }
}
