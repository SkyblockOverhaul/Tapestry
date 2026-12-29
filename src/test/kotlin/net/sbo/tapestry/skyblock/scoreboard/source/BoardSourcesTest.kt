package net.sbo.tapestry.skyblock.scoreboard.source

import net.sbo.tapestry.skyblock.Election
import net.sbo.tapestry.skyblock.scoreboard.EventKind
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BoardSourcesTest {
    @AfterEach
    fun clear() = Party.clear()

    private fun party(vararg lines: String) {
        for (line in lines) Party.chat(line) { "Me" }
    }

    @Test
    fun followsThePartyInTheChat() {
        party("You have joined [MVP+] Leader's party!", "You'll be partying with: [VIP] Second, Third", "[MVP++] Fourth joined the party.")
        assertEquals(listOf("Leader", "Me", "Second", "Third", "Fourth"), Party.members.map { it.name })
        assertEquals("Leader", Party.leader)
        party("Third has left the party.", "[VIP] Second has disconnected, they have 5 minutes to rejoin before they are removed from the party.")
        assertEquals(listOf("Leader", "Me", "Second", "Fourth"), Party.members.map { it.name })
        assertTrue(Party.members.first { it.name == "Second" }.offline)
        party("The party was transferred to [MVP++] Fourth because [MVP+] Leader left")
        assertEquals("Fourth" to 3, Party.leader to Party.members.size)
        party("You left the party.")
        assertTrue(Party.members.isEmpty())
        assertFalse(Party.chat("Party > [MVP+] Someone: hello") { "Me" })
    }

    @Test
    fun readsThePartyList() {
        party("Party Members (3)", "Party Leader: [MVP+] Boss \u25cf", "Party Moderators: [VIP] Mod \u25cf", "Party Members: One \u25cf [MVP] Two \u25cf")
        assertEquals(listOf("Boss", "Mod", "One", "Two"), Party.members.map { it.name })
        assertEquals("Boss", Party.leader)
    }

    @Test
    fun readsTheTabList() {
        val groups = BoardTab.group(listOf("         Players (17)", "[469] Someone", "               Info", "Area: Hub", " Server: mini1", " Gems: 5.5k", "", "Profile: Apple", " Soulflow: 113,117"))
        assertEquals(listOf("Area: Hub", " Server: mini1", " Gems: 5.5k"), groups["area"])
        assertEquals(setOf("area", "profile"), groups.keys)
        assertEquals("136d", BoardTab.cookie(emptyList(), listOf("", "Cookie Buff", "4 months, 16 days", "").joinToString("\n")))
        assertEquals("Expired", BoardTab.cookie(emptyList(), listOf("Cookie Buff", "Not active! Obtain booster cookies").joinToString("\n")))
        assertNull(BoardTab.cookie(listOf("Area: Hub"), ""))
        assertEquals("3d 4h", BoardTab.cookie(listOf(" Cookie Buff: 3d 4h"), ""))
    }

    @Test
    fun readsMenusAndTheChat() {
        val memory = BoardMemory()
        val reader = BoardReader()
        assertTrue(reader.menu(memory, "Your Bags", listOf("Accessory Bag" to listOf("Accessory Power: 2,282", "", "Selected Power: Hurtful", "Tuning:", " +323\u2726 Speed", " +10\u2741 Strength", ""))))
        assertEquals(listOf("Hurtful", "2,282"), listOf(memory.power, memory.accessoryPower))
        assertEquals(listOf("323\u2726", "10\u2741"), memory.tunings)
        assertTrue(reader.chat(memory, "   Zombie Slayer LVL 8 - Next LVL in 100,000 XP!"))
        assertEquals(900_000L, memory.slayerXp["ZOMBIE"])
        assertEquals(8, SlayerKind.ZOMBIE.level(900_000L))
        assertTrue(reader.chat(memory, "   RNG Meter - 21,677,112 Stored XP"))
        assertEquals(21_677_112L, memory.slayerMeter["ZOMBIE"])
        assertTrue(reader.arrow(memory, "Flint Arrow", listOf("Arrows Remaining: 1,234")))
        assertEquals(1234, memory.arrows)
    }

    @Test
    fun remembersTheGuestsOfJerry() {
        val guests = JerryGuests()
        val turn = 6 * 3_600_000L
        val start = SkyBlockTime.mayorSince(1_800_000_000_000L)
        val lore = listOf("Statspocalypse", "", "Perkpocalypse Perks:", " Pathfinder", " Slayer XP Buff", "")
        assertFalse(guests.read(listOf("Perks"), start))
        assertTrue(guests.read(lore, start + turn + 1))
        assertFalse(guests.read(lore, start + turn + 2))
        assertEquals("Aatrox", guests.current(start + 7 * turn + 5)?.name)
        assertEquals(listOf("Pathfinder", "Slayer XP Buff"), guests.current(start + turn)?.perks?.map { it.name })
        assertNull(guests.current(start + 2 * turn))
        assertNull(guests.current(start - 1))
        assertEquals(turn - 5, guests.left(start + turn + 5))
    }

    @Test
    fun knowsTheClockOfSkyBlock() {
        val start = 1_559_829_300_000L
        assertEquals("12:00am", SkyBlockTime.clock(start))
        assertEquals("7:30pm", SkyBlockTime.clock(start + 50_000L * 39 / 2))
        assertEquals("2m", SkyBlockTime.span(125_000L))
        assertEquals("45s", SkyBlockTime.span(45_999L))
        assertEquals("3d 8h", SkyBlockTime.span((3 * 24 + 8) * 3_600_000L))
        assertTrue(SkyBlockTime.untilMayor(start) in 1..446_400_000L)
    }

    @Test
    fun peopleAreNoWidgets() {
        val groups = BoardTab.group(listOf("Players (17)", "[469] Someone", "\u2620 [12] Emblem", "and 23 other players...", "Info", "Pet:", " Griffin", "Info", " Level 100"))
        assertEquals(mapOf("pet" to listOf("Pet:", " Griffin", " Level 100")), groups)
    }

    @Test
    fun findsEveryPowder() {
        val widgets = mapOf("powders" to listOf("Powders:", " Mithril: 5"), "forest-whispers" to listOf("Forest Whispers: 12,345"), "pet" to listOf("Pet: 1"))
        assertEquals(listOf("Mithril: 5", "Forest Whispers: 12,345"), BoardTab.powders(widgets))
    }

    @Test
    fun aResetTreeSpentNothing() {
        val memory = BoardMemory().apply {
            spent["Mithril"] = 500L
            spent["Forest"] = 7L
        }
        assertTrue(BoardReader().menu(memory, "Heart of the Mountain", listOf("Reset Heart of the Mountain" to listOf("- 1,000 Gemstone Powder"))))
        assertEquals(mapOf("Mithril" to 0L, "Gemstone" to 1000L, "Glacite" to 0L, "Forest" to 7L), memory.spent.toMap())
    }

    @Test
    fun eventsOfTheScoreboardShowOnce() {
        assertNull(BoardSources.listed(listOf("Event: Spooky Festival", " Ends In: 5m"), true))
        assertEquals(EventKind.STARTING_SOON_TABLIST, BoardSources.listed(listOf("Event: Spooky Festival", " Starts In: 5m"), true)?.first)
        assertEquals(EventKind.ACTIVE_TABLIST to listOf("Fishing Festival", " Ends In: 5m"), BoardSources.listed(listOf("Event: Fishing Festival", " Ends In: 5m"), false))
    }

    @Test
    fun onlyRealMessagesEndTheParty() {
        party("[MVP+] Someone joined the party.")
        assertFalse(Party.chat("Party > Someone: You left the party.") { "Me" })
        assertEquals(2, Party.members.size)
        party("[MVP+] Someone has disbanded the party!")
        assertTrue(Party.members.isEmpty())
    }

    @Test
    fun asksForTheNewMayorSooner() {
        val start = SkyBlockTime.mayorSince(1_800_000_000_000L)
        assertEquals(120_000L, Election.delay(start + 60_000L, 0L))
        assertEquals(1_200_000L, Election.delay(start + 60_000L, start))
        assertEquals(1_200_000L, Election.delay(start + 3_600_000L, 0L))
        assertEquals(70_000L, Election.delay(start - 10_000L, 0L))
    }
}
