package net.sbo.tapestry.skyblock.scoreboard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TabSectionsTest {
    @Test
    fun readsNamedFieldsWithoutCollectingPlayerNames() {
        val rows = TabSections.parse(listOf(
            "Profile: Apple", "Active Pet:", "[Lvl 100] Bee", "RandomPlayer",
            "Mayor: Diana", "- Mythological Ritual", "Minister: Cole", "OtherPlayer",
            "Party: 3", "Party Leader: Alex", "Area: Hub"
        ))
        assertEquals(listOf("Profile: Apple"), rows[Section.PROFILE])
        assertEquals(listOf("Pet: [Lvl 100] Bee"), rows[Section.PET])
        assertEquals(listOf("Mayor: Diana", "- Mythological Ritual"), rows[Section.MAYOR])
        assertEquals(listOf("Minister: Cole"), rows[Section.MINISTER])
        assertEquals(listOf("Party: 3", "Party Leader: Alex"), rows[Section.PARTY])
        assertEquals(5, rows.size)
    }

    @Test
    fun keepsPowdersTogetherAndStopsAtBlankLines() {
        val rows = TabSections.parse(listOf(
            "Pet:", "", "Player", "Mithril Powder: 12,300", "Gemstone Powder: 4,500"
        ))
        assertEquals(setOf(Section.POWDER), rows.keys)
        assertEquals(2, rows.getValue(Section.POWDER).size)
    }
}
