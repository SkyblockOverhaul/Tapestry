package net.sbo.tapestry.skyblock.scoreboard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SectionRulesTest {
    private fun sort(vararg lines: String): List<Section> {
        var group = Section.OTHER
        return lines.map { line -> SectionRules.classify(line, group).also { group = SectionRules.following(it) } }
    }

    @Test
    fun findsTheLocationBelowTheTimeWithAnyIcon() {
        for (icon in listOf("\u23e3", "\u0444", "\ue07f", "\ud83d\udccd")) {
            assertEquals(
                listOf(Section.LOBBY, Section.DATE, Section.TIME, Section.AREA, Section.PURSE, Section.BITS),
                sort("12/22/26 m14AT", "Summer 21st", "4:50pm", "$icon Village", "Purse: 52,367,290", "Bits: 129,452")
            )
        }
    }

    @Test
    fun onlyTheLineRightBelowTheTimeIsTheLocation() {
        assertEquals(listOf(Section.TIME, Section.AREA, Section.OTHER), sort("4:50pm", "\ue018 Garden", "Something"))
        assertEquals(Section.AREA, SectionRules.classify("Plot - 3", Section.OTHER))
        assertEquals(
            listOf(Section.SLAYER, Section.SLAYER, Section.SLAYER, Section.FOOTER),
            sort("Slayer Quest", "Voidgloom Seraph IV", "(16,650/22k) Combat", "www.hypixel.net")
        )
    }
}
