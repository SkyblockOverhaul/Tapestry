package net.sbo.tapestry.skyblock.scoreboard

import net.sbo.tapestry.skyblock.Election
import net.sbo.tapestry.skyblock.scoreboard.source.SkyBlockTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LineColorsTest {
    private val people = listOf(
        Election.Person("Aatrox", listOf(Election.Perk("SLASHED Pricing", ""), Election.Perk("Pathfinder", ""))), Election.Person("Finny", listOf(Election.Perk("Grand Feast", "")))
    )
    private val server = mapOf("Event: Year of the Seal" to "§e§lEvent: §9Year of the Seal", "Ends In: 45h" to "§fEnds In: §e45h")
    private val colors = LineColors(server::get, true, people)

    @Test
    fun colorsTheKnownLines() {
        assertEquals("§8[§4611§8] §7(§b27§3/§b100§7)", colors.paint(Section.LEVEL, "SB Level: [611] 27/100 XP"))
        assertEquals("Bank: 1B§7/§r85.7M", colors.paint(Section.BANK, "Bank: 1B / 85.7M"))
        assertEquals("1,381,336§7/§r0 | 93", colors.paint(Section.STATS, "1,381,336/0 | 93"))
        assertEquals("Power: Hurtful §7(§62,282§7)", colors.paint(Section.POWER, "Power: Hurtful (2,282)"))
        assertEquals("Tunings: §9☣323§7, §f✦13.5§7", colors.paint(Section.TUNINGS, "Tunings: 323☣, 13.5✦"))
        val times = listOf("07:05 ☀", "04:52", "4:52am \uE0A0", "7:00pm", "12:10pm ☀")
        assertEquals(listOf("07:05 §e☀", "04:52 §b☽", "4:52am §b☽", "7:00pm §b☽", "12:10pm §e☀"), times.map { colors.paint(Section.TIME, it) })
    }

    @Test
    fun mayorsHaveTheirOwnColors() {
        assertEquals("Mayor: §3Aatrox§7, §cFinny§7 §7(§e3d, 2h§7)", colors.paint(Section.MAYOR, "Mayor: Aatrox, Finny (3d 2h)"))
        assertEquals("§7- §3Pathfinder", colors.paint(Section.MAYOR, "- Pathfinder"))
        assertEquals("§7- §cGrand Feast", colors.paint(Section.MAYOR, "- Grand Feast"))
    }

    @Test
    fun serverLinesKeepTheirColors() {
        assertEquals("§e§lEvent: §9Year of the Seal", colors.paint(Section.EVENT, "Event: Year of the Seal"))
        assertEquals("§9Year of the Seal", colors.paint(Section.EVENT, "Year of the Seal"))
        assertEquals("§fEnds In: §e45h", colors.paint(Section.WIDGETS, " Ends In: 45h"))
        assertEquals("New", colors.paint(Section.OTHER, "New"))
    }

    @Test
    fun timesUseTheTwoLargestUnits() {
        val texts = listOf("1M 14d", "35h  ", "4 months, 16 days", "Expired", "3d 4h")
        assertEquals(listOf("44d", "1d 11h", "136d", "Expired", "3d 4h"), texts.map(SkyBlockTime::shorter))
    }
}
