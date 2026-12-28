package net.sbo.tapestry.skyblock.tablist.content

import net.sbo.tapestry.skyblock.tablist.ServerPalette
import net.sbo.tapestry.skyblock.tablist.view.TabLayout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TabContentTest {
    private fun line(text: String) = TabLine(listOf(TextPart(text)))

    private fun column(vararg lines: String) = lines.toList() + List(20 - lines.size) { "" }

    private val hub = (column("Players (2)", "[468] [SBO Owner] D4rkSwift", "[12] Alex_1") +
        column("Players (2)") +
        column("Info", "Area: Hub", " Server: mini33AN", " Gems: 8.2k", "", "Profile: Cucumber", " Bank: 1M / 1.4M", "", "Pet:", " [Lvl 100] Griffin", " MAX LEVEL") +
        column("Info", "Stats:", " Strength: 1967", "", "Active Effects: (40)", " God Potion: 37h")).map(::line)

    @Test
    fun splitsPeopleAndWidgets() {
        val content = TabContent.parse(hub)
        assertEquals(listOf(2), content.people.map { it.lines.size })
        assertEquals(listOf("area", "profile", "pet", "stats", "active-effects"), content.widgets.map { it.key })
        assertEquals(listOf(2, 1, 2, 1, 1), content.widgets.map { it.lines.size })
    }

    @Test
    fun widgetsWithoutBlankLineStaySeparate() {
        val content = TabContent.parse(listOf("Area: Hub", " Server: m1", "Pet:", " Bee", "", "Pet:", " Cat").map(::line))
        assertEquals(listOf("area", "pet", "pet-2"), content.widgets.map { it.key })
    }

    @Test
    fun unknownColumnHeadingEndsThePeople() {
        val dungeon = (column("Party (1)", "[468] D4rkSwift (Mage XL)") + column("Dungeon Stats", " Cleared: 10%") + column() + column()).map(::line)
        val content = TabContent.parse(dungeon)
        assertEquals(1, content.people.single().lines.size)
        assertEquals("dungeon-stats", content.widgets.single().key)
    }

    @Test
    fun playersWithoutHeadingNeverBecomeWidgets() {
        val loading = (listOf("[26] ARCADEGAMERyt") + column("Players (2)", "[322] Apqle") + column("Info", "Area: Hub", " Server: m1") + column() +
            List(19) { "" }).map(::line)
        val content = TabContent.parse(loading)
        assertEquals(listOf("area"), content.widgets.map { it.key })
        assertEquals(2, content.people.sumOf { it.lines.size })
        assertEquals(emptyList<String>(), TabContent.parse(column("Info", "Area: Hub", "[7] oSnoxw").map(::line)).widgets.map { it.key } - "area")
    }

    @Test
    fun reorderKeepsUnlistedKeysInPlace() {
        assertEquals(listOf("pet", "mining", "area", "stats"), TabContent.reorder(listOf("area", "mining", "pet"), listOf("pet", "area", "stats")))
    }

    @Test
    fun countsPlayersTheServerDoesNotList() {
        assertEquals(58, TabContent.parse(listOf("Players (58)", "[1] Aa", "[2] Bb").map(::line)).people.single().total)
        assertEquals(2, TabContent.parse(listOf("Players (1)", "[1] Aa", "[2] Bb").map(::line)).people.single().total)
        assertEquals(1, TabContent.parse(listOf("[1] Aa").map(::line)).people.single().total)
    }

    @Test
    fun countLineOfTheServerIsNoPlayer() {
        val lobby = TabContent.parse(listOf("Players (60)", "[1] Aa", "[2] Bb", "and 58 other players...").map(::line)).people.single()
        assertEquals(listOf("Aa", "Bb"), lobby.members.map { TabContent.playerName(it.single()) })
        assertEquals(60, lobby.total)
        assertEquals(24, TabContent.parse(listOf("Players (2)", "[1] Aa", "and 23 other players...").map(::line)).people.single().total)
    }

    @Test
    fun detailsStayWithTheirPlayer() {
        val party = TabContent.parse(listOf("Party (2)", "[300] Alpha (Mage L)", " Ultimate: Ready", " Revive Stones: 1", "[468] Me (Tank L)", " Ultimate: 10s").map(::line)).people.single()
        assertEquals(listOf(3, 2), party.members.map { it.size })
        assertEquals(2, party.total)
        assertEquals(3, TabContent.parse(listOf("Coop (3)", "[468] Me", " Saotzur (Offline 35d+)", " Bountym (Offline 35d+)").map(::line)).people.single().members.size)
    }

    @Test
    fun readsPlayers() {
        val (first, second) = TabContent.parse(hub).people.single().lines
        assertEquals(468, TabContent.level(first))
        assertEquals("D4rkSwift", TabContent.playerName(first))
        assertEquals("Alex_1", second.cut(TabContent.levelEnd(second)).joinToString("") { it.text })
        assertTrue(TabContent.isSelf(second, "Alex_1"))
        assertFalse(TabContent.isSelf(second, "Alex"))
    }

    @Test
    fun readsLevelsBetweenEmblems() {
        val line = line("\u2660[626]\u2660 \u2620 4kEloFaceit \u2620")
        assertEquals(626, TabContent.level(line))
        assertTrue(TabContent.isPerson(line))
        assertEquals("4kEloFaceit", TabContent.playerName(line))
        assertEquals("\u2620 4kEloFaceit \u2620", line.cut(TabContent.levelEnd(line)).joinToString("") { it.text })
        assertEquals(0, TabContent.level(line("SB Level: [468] 97/100 XP")))
        assertEquals(0, TabContent.level(line("[Lvl 100] Griffin")))
    }

    @Test
    fun readsColorSwapsOfThePack() {
        val shader = "case 0x5555FF: return getModifiedNormalColor(0x459BFF, color.a); case 0x15153F: return getModifiedShadowColor(0x459BFF, color.a);"
        assertEquals(mapOf(0x5555FF to 0x459BFF), ServerPalette.parse(shader))
    }

    @Test
    fun cutsKeepTheLook() {
        val line = TabLine(listOf(TextPart(" Strength: "), TextPart("19", 0xff0000), TextPart("67 ", 0x00ff00)))
        val colon = line.raw.indexOf(':')
        assertEquals(listOf(TextPart("Strength")), line.cut(0, colon))
        assertEquals(listOf(TextPart("19", 0xff0000), TextPart("67", 0x00ff00)), line.cut(colon + 1))
    }

    @Test
    fun ordersStoredKeysFirst() {
        assertEquals(listOf("pet", "players", "area"), TabContent.ordered(listOf("pet", "gone", "players"), listOf("players", "area", "pet")))
        assertEquals("Active Effects", TabContent.title(TabContent.key("Active Effects: (40)")))
    }

    @Test
    fun fillsColumnsWithoutSplittingCards() {
        assertEquals(listOf(listOf(0, 1), listOf(2)), TabLayout.columns(listOf(5, 5, 5), emptySet(), 12))
        assertEquals(listOf(listOf(0), listOf(1), listOf(2)), TabLayout.columns(listOf(3, 20, 3), setOf(1), 12))
        assertEquals(listOf(listOf(0), listOf(1)), TabLayout.columns(listOf(40, 3), emptySet(), 12))
        assertEquals(listOf(listOf(0, 1), listOf(2, 3)), TabLayout.balanced(listOf(5, 5, 5, 5), emptySet(), 17))
    }
}
