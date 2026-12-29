package net.sbo.tapestry.skyblock.scoreboard

import net.sbo.tapestry.api.style.StyleProp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LineFormatTest {
    @Test
    fun keepsLabelsSeparateFromValuesAndPerks() {
        assertEquals("Coins: 1.2M", LineFormat.label("Piggy: 1.2M", "Coins:"))
        assertEquals("Pet: Bee", LineFormat.withoutLevel("Pet: [Lvl 100] Bee"))
        assertEquals("- Event: Diana", LineFormat.label("- Event: Diana", "Mayor"))
        assertEquals("Party Leader: Alex", LineFormat.label("Party Leader: Alex", "Group"))
        assertEquals(true, LineFormat.inDungeon("The Catacombs (F7)"))
        assertEquals(false, LineFormat.inDungeon("Dungeon Hub"))
        assertEquals(true, LineFormat.inSlayerArea("⏣ Crypts"))
        assertEquals(false, LineFormat.inSlayerArea("⏣ Your Island"))
        assertEquals(true, LineFormat.isEvent("Jacob's Contest 12m"))
        assertEquals(true, LineFormat.isEvent("Spooky Festival"))
        assertEquals(false, LineFormat.isEvent("Purse: 100"))
        assertTrue(LineFormat.eventPriority("Jacob's Contest 12m") < LineFormat.eventPriority("Next Event: Spooky"))
        assertTrue(LineFormat.eventPriority("Mining Fiesta") < LineFormat.eventPriority("Next Event: Fiesta"))
        assertEquals("", LineFormat.season("01/02/26 m1A"))
    }

    @Test
    fun emitsPerSideBorderColorsOnlyWhenEnabled() {
        val disabled = StyleProp.css(mapOf("borderWidth" to "2", "borderSides" to "false", "borderTop" to "#ff0000ff"))
        assertTrue("border-top-color" !in disabled)
        val enabled = StyleProp.css(mapOf(
            "borderWidth" to "2", "borderSides" to "true",
            "borderTop" to "#ff0000ff", "borderBottom" to "#00ff00ff"
        ))
        assertTrue("border-top-color: rgba(255, 0, 0, 1.0);" in enabled)
        assertTrue("border-bottom-color: rgba(0, 255, 0, 1.0);" in enabled)
    }

    @Test
    fun removesChangesTheServerCutOff() {
        for (cut in listOf(" (+1,839,", " (+183,9", " (+", " (", " (+1,839)")) {
            assertEquals("Purse: 28,612,345", LineFormat.withoutGain("Purse: 28,612,345$cut"))
            val rows = SidebarReader.sort("SKYBLOCK", listOf("Purse: 28,612,345$cut"), null).rows
            assertEquals(listOf("Purse: 28,612,345"), rows[Section.PURSE])
        }
        assertEquals("Bank: 58.8M / 1.6M", LineFormat.withoutGain("Bank: 58.8M / 1.6M"))
    }

    @Test
    fun changesOnlyValidTimes() {
        assertEquals("00:05 12:30 21:15", LineFormat.clock("12:05am 12:30 PM 9:15pm"))
        assertEquals("13:00pm 3:72am", LineFormat.clock("13:00pm 3:72am"))
    }

    @Test
    fun preservesLobbyAndSeason() {
        val line = "1/2/26 m123A"
        assertEquals("02/01/26 m123A", LineFormat.date(line, "day"))
        assertEquals("26-01-02 m123A", LineFormat.date(line, "year"))
        assertEquals(line, LineFormat.date(line, null))
        assertEquals("Winter 23rd", LineFormat.date("Winter 23rd", "day"))
    }

    @Test
    fun roundsAcrossUnitsAndLeavesShortValuesAlone() {
        assertEquals("Piggy: 1M (+20)", LineFormat.compact("Piggy: 999,999 (+20)"))
        assertEquals("Bank: 1.2B / 3B", LineFormat.compact("Bank: 1,200,000,000 / 3B"))
        assertEquals("Bits: 12.3k", LineFormat.compact("Bits: 12345"))
        assertEquals("Purse: 999.5", LineFormat.compact("Purse: 999.5"))
    }
}
