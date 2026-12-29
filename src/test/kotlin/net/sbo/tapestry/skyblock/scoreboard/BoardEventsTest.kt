package net.sbo.tapestry.skyblock.scoreboard

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.text.LiveValues
import net.sbo.tapestry.style.ElementLook
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BoardEventsTest {
    @Test
    fun knowsTheKindOfALine() {
        val lines = mapOf(
            "Keys: \u25a0 \u2717 \u25a0 0x" to EventKind.DUNGEONS, "[M] Player [Lv42]" to EventKind.DUNGEONS, "Wave: 3" to EventKind.KUUDRA,
            "Dragon HP: 8,500,000 \u2764" to EventKind.DAMAGE, "Boss: 45%" to EventKind.MAGMA_BOSS, "Your Wither Essence: 1,234" to EventKind.ESSENCE,
            "Flight Duration: 3:05:10" to EventKind.FLIGHT_DURATION, " \u26a1 Redstone: 4%" to EventKind.REDSTONE, "Jacob's Contest" to EventKind.JACOBS_CONTEST,
            "GOLD medals: 3" to EventKind.JACOB_MEDALS, "\u1805 Mithril: 1,234" to EventKind.MINING, "Effigies: \u29ef\u29ef" to EventKind.RIFT,
            "Spooky Festival 12:34" to EventKind.SPOOKY, "Server closing: 0:45" to EventKind.SERVER_RESTART, "Queued: Kuudra" to EventKind.QUEUE
        )
        for ((line, kind) in lines) assertEquals(kind, EventKind.of(line), line)
        assertNull(EventKind.of("Village"))
    }

    @Test
    fun aLocationBelowTheTimeIsNeverAnEvent() {
        assertEquals(Section.AREA, SectionRules.classify("\ue067 Dragon's Nest", Section.AREA))
        assertEquals(Section.AREA, SectionRules.classify("\u23e3 Mithril Deposits", Section.OTHER))
        assertEquals(Section.MOTES, SectionRules.classify("Motes: 439,106", Section.OTHER))
        assertEquals(Section.LOBBY, SectionRules.classify("12/28/26 m102U", Section.OTHER))
    }

    @Test
    fun newSectionsGoBesideTheirNeighbor() {
        val order = Section.ordered(listOf("PURSE", "TITLE", "FOOTER"))
        assertEquals(listOf(Section.PURSE, Section.MOTES), order.take(2))
        assertEquals(Section.LOBBY, order[order.indexOf(Section.TITLE) + 1])
        assertEquals(Section.entries.toSet(), order.toSet())
        assertEquals(Section.entries, Section.ordered(emptyList()))
    }

    @Test
    fun addsUpChanges() {
        var now = 1000L
        val tracker = GainTracker { now }
        assertEquals("", tracker.follow(Section.PURSE, 100.0))
        assertEquals(" (+1,500)", tracker.follow(Section.PURSE, 1600.0))
        now += 3000
        assertEquals(" (+1,400)", tracker.follow(Section.PURSE, 1500.0))
        now += 6000
        assertEquals("", tracker.follow(Section.PURSE, 1500.0))
        assertEquals(" (-2)", tracker.follow(Section.PURSE, 1498.0))
    }

    @Test
    fun movesTheLabel() {
        fun read(order: String?) = LabelText.of(Section.PURSE, "Purse: 5 (+1)", order)?.parts?.joinToString("") { it.first }
        assertEquals("Purse: 5 (+1)", read(null))
        assertEquals("5 (+1) Purse", read("after"))
        assertEquals("5 (+1)", read("off"))
        assertNull(LabelText.of(Section.AREA, "A: b", "off"))
    }

    @Test
    fun anExpiredChangeEndsOnce() {
        var now = 1000L
        val tracker = GainTracker { now }
        tracker.follow(Section.PURSE, 100.0)
        tracker.follow(Section.PURSE, 200.0)
        assertFalse(tracker.ended())
        now += 6000
        assertTrue(tracker.ended())
        assertFalse(tracker.ended())
        tracker.follow(Section.PURSE, 300.0)
        now += 6000
        assertEquals(" (+5)", tracker.follow(Section.PURSE, 305.0))
    }

    @Test
    fun aRoundedValueIsNoChange() {
        val tracker = GainTracker { 1000L }
        tracker.follow(Section.BANK, 1_200_000.0, 100_000.0)
        assertEquals("", tracker.follow(Section.BANK, 1_234_567.0, 1.0))
        assertEquals(" (+10)", tracker.follow(Section.BANK, 1_234_577.0, 1.0))
    }

    @Test
    fun otherGamesKeepTheirOrder() {
        val source = listOf("Diamond II in 3:45", "", "Kills: 3", "Purse: 5", "www.hypixel.net")
        val rows = SidebarReader.sort("BED WARS", source, "all", outside = true)
        assertEquals(listOf("Diamond II in 3:45", "", "Kills: 3", "Purse: 5"), rows.rows[Section.OTHER])
        assertEquals(setOf(Section.TITLE, Section.OTHER, Section.FOOTER), rows.rows.keys)
        assertTrue(rows.events.isEmpty())
    }

    @Test
    fun kuudraKeepsItsSharedLines() {
        val events = SidebarReader.sort("SKYBLOCK", listOf("Wave: 3", "Time Elapsed: 10s", "Starting in: 0:10"), null).events
        assertEquals(setOf(EventKind.KUUDRA), events.keys)
        assertEquals(EventKind.WINTER, EventKind.of("Event Start: 1:00"))
    }

    private fun style(vararg values: Pair<String, String>) = BoardStyle(ElementLook().apply { update(mapOf(Section.EVENT.part to mapOf(*values))) })

    @Test
    fun eventsSortWithoutAnOwnOrder() {
        val events = linkedMapOf(EventKind.VOTING to listOf("Election"), EventKind.SPOOKY to listOf("Spooky Festival"), EventKind.BROODMOTHER to listOf("Broodmother: Soon"))
        assertEquals(listOf("Spooky Festival", "Broodmother: Soon", "Election"), SectionLines.events(events, style(), emptyList(), emptySet()))
        assertEquals(events.values.flatten(), SectionLines.events(events, style(StyleProp.SORT_EVENTS.key to "false"), emptyList(), emptySet()))
        assertEquals("Election", SectionLines.events(events, style(), listOf("VOTING"), emptySet()).first())
    }

    @Test
    fun betterTogetherStandsAboveThePlayers() {
        val events = mapOf(EventKind.MINING to listOf("Event: Raffle", "Nearby Players: 3"))
        assertEquals(listOf("Event: Raffle", "Better Together", "Nearby Players: 3"), SectionLines.events(events, style(StyleProp.TOGETHER.key to "true"), emptyList(), emptySet()))
    }

    @Test
    fun theDayClockCanHideItsMinutes() {
        val look = ElementLook().apply { update(mapOf(Section.TIME.part to mapOf(StyleProp.CLOCK_24.key to "true", StyleProp.TIME_MINUTES.key to "false"))) }
        val rows = mutableMapOf(Section.TIME to mutableListOf("4:20pm"))
        SectionLines.apply(rows, BoardStyle(look))
        assertEquals(listOf("16"), rows[Section.TIME])
    }

    @Test
    fun theRiftIsNoLocation() {
        assertEquals("Wyld Woods", LiveValues.values(listOf("Rift Dimension", "\u0444 Wyld Woods"))[Section.AREA])
    }
}
