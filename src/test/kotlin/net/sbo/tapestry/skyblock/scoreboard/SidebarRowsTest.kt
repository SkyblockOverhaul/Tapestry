package net.sbo.tapestry.skyblock.scoreboard

import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SidebarRowsTest {
    private fun rows(footer: String, outside: Boolean = false, vararg styles: Pair<Section, Map<String, String>>): List<String> {
        val look = ElementLook().apply { update(styles.associate { (section, values) -> section.part to values }) }
        val lines = mutableMapOf(Section.TITLE to mutableListOf("SKYBLOCK"), Section.FOOTER to mutableListOf(footer))
        return SidebarRows.of(lines, look, Section.entries, emptySet(), emptyMap(), false, outside).map { it.second }
    }

    private val title = Section.TITLE to mapOf("customText" to "One | Two", "titleOutside" to "false")

    @Test
    fun ownTitlesCanHaveSeveralLines() {
        assertEquals(listOf("One", "Two", "www.hypixel.net"), rows("www.hypixel.net", false, title))
        assertEquals(listOf("SKYBLOCK", "www.hypixel.net"), rows("www.hypixel.net", true, title))
    }

    @Test
    fun alphaHasItsOwnFooter() {
        val footer = Section.FOOTER to mapOf("customText" to "Main", "alphaText" to "Test | server")
        assertEquals(listOf("SKYBLOCK", "Main"), rows("www.hypixel.net", false, footer))
        assertEquals(listOf("SKYBLOCK", "Test", "server"), rows("alpha.hypixel.net", false, footer))
        assertEquals(listOf("SKYBLOCK", "Main"), rows("alpha.hypixel.net", false, Section.FOOTER to mapOf("customText" to "Main")))
    }

    @Test
    fun theFooterStaysLastInOtherGames() {
        val order = listOf(Section.TITLE, Section.FOOTER, Section.OTHER)
        fun shown(outside: Boolean): List<String> {
            val lines = mutableMapOf(Section.TITLE to mutableListOf("BED WARS"), Section.OTHER to mutableListOf("Map: Lotus"), Section.FOOTER to mutableListOf("www.hypixel.net"))
            return SidebarRows.of(lines, ElementLook(), order, emptySet(), emptyMap(), false, outside).map { it.second }
        }
        assertEquals(listOf("BED WARS", "Map: Lotus", "www.hypixel.net"), shown(true))
        assertEquals(listOf("BED WARS", "www.hypixel.net", "Map: Lotus"), shown(false))
    }

    private val gap = mapOf("gapAbove" to "true")

    private fun spaced(hidden: Set<String>, rows: Map<Section, List<String>>, separators: String? = null, vararg gaps: Section): List<String> {
        val styles = gaps.associate { it.part to gap } + (Looks.DISPLAY to listOfNotNull(separators?.let { "separators" to it }).toMap())
        val lines = rows.mapValuesTo(LinkedHashMap()) { it.value.toMutableList() }
        return SidebarRows.of(lines, ElementLook().apply { update(styles) }, Section.entries, hidden, emptyMap(), false).map { it.second }
    }

    @Test
    fun aSectionWithoutLinesHandsItsGapOn() {
        val rows = mapOf(Section.TITLE to listOf("SKYBLOCK"), Section.BITS to listOf("Bits: 5"))
        assertEquals(listOf("SKYBLOCK", "", "Bits: 5"), spaced(emptySet(), rows, null, Section.PURSE))
        assertEquals(listOf("SKYBLOCK", "Bits: 5"), spaced(setOf("PURSE"), rows, null, Section.PURSE))
        assertEquals(listOf("SKYBLOCK", "Bits: 5"), spaced(emptySet(), rows, null, Section.TITLE, Section.FOOTER))
    }

    @Test
    fun gapsAndBlankLinesOfTheServerDoNotAddUp() {
        val purse = Section.PURSE to listOf("", "Purse: 5")
        for (mode in listOf("one", "all")) {
            assertEquals(listOf("Purse: 5"), spaced(emptySet(), mapOf(purse), mode, Section.PURSE))
            assertEquals(listOf("SKYBLOCK", "", "Purse: 5"), spaced(emptySet(), mapOf(Section.TITLE to listOf("SKYBLOCK"), purse), mode, Section.PURSE))
        }
    }
}
