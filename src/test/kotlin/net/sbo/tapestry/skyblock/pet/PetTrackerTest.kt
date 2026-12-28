package net.sbo.tapestry.skyblock.pet

import java.util.Locale
import net.sbo.tapestry.skyblock.pet.data.Pet
import net.sbo.tapestry.skyblock.pet.data.PetCatalog
import net.sbo.tapestry.skyblock.pet.data.PetTier
import net.sbo.tapestry.skyblock.pet.read.PetTab
import net.sbo.tapestry.skyblock.pet.read.PetWidget
import net.sbo.tapestry.skyblock.pet.read.Tinted
import net.sbo.tapestry.skyblock.pet.view.PetLooks
import net.sbo.tapestry.skyblock.pet.view.PetProgress
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class PetTrackerTest {
    private var now = 100_000L
    private val tracker = PetTracker { now }
    private val griffin = Pet("GRIFFIN", PetTier.LEGENDARY, 16_350_000.0, "FOUR_EYED_FISH", uuid = "a")
    private val wolf = Pet("WOLF", PetTier.LEGENDARY, 1_000_000.0, uuid = "b")

    @BeforeEach
    fun fill() {
        tracker.exact(wolf, false)
        tracker.exact(griffin, true)
        now += 10_000L
    }

    private fun tab(name: String, xp: String, item: String? = null) = PetTab(tracker).read(
        listOfNotNull("Pet:", " $name", item?.let { " $it" }, " $xp").map(Tinted::of)
    )

    @Test
    fun growsWithSkillXp() {
        tracker.taming(50)
        tracker.actionBar("+100 Combat (1,000/5,000)")
        assertEquals(16_350_150.0, tracker.current!!.xp, 0.01)
        tracker.actionBar("+100 Farming (1,000/5,000)")
        assertEquals(16_350_200.0, tracker.current!!.xp, 0.01)
    }

    @Test
    fun sharesXp() {
        tracker.taming(50)
        tracker.share(listOf("b", "", ""))
        tracker.actionBar("+100 Combat (1,000/5,000)")
        assertEquals(1_000_015.0, tracker.box.pets.getValue("b").xp, 0.01)
    }

    @Test
    fun takesOverTheExactXpOfTheTab() {
        val level = griffin.level
        val start = griffin.kind.start(PetTier.LEGENDARY, level)
        assertEquals(PetWidget.FULL, tab("\u00a77[Lvl $level] \u00a76Griffin", "%,d/900k XP (1%%)".format(Locale.ROOT, 16_351_000L - start), "\u00a75Four-Eyed Fish"))
        assertEquals("a", tracker.current?.uuid)
        assertEquals(16_351_000.0, tracker.current!!.xp, 0.01)
    }

    @Test
    fun ignoresAnOldTabRightAfterAGain() {
        val level = griffin.level
        val old = "%,d/900k XP (1%%)".format(Locale.ROOT, 16_350_000L - griffin.kind.start(PetTier.LEGENDARY, level))
        tracker.actionBar("+100 Combat (1,000/5,000)")
        tab("\u00a77[Lvl $level] \u00a76Griffin", old)
        assertEquals(16_350_100.0, tracker.current!!.xp, 0.01)
    }

    private fun griffinTab(xp: Double, level: Int = griffin.level) =
        tab("\u00a77[Lvl $level] \u00a76Griffin", "%,d/900k XP (1%%)".format(Locale.ROOT, xp.toLong() - griffin.kind.start(PetTier.LEGENDARY, level)))

    @Test
    fun asksAgainWhileTheTabHangsBehind() {
        val widget = PetTab(tracker)
        val lines = listOf("Pet:", " \u00a77[Lvl ${griffin.level}] \u00a76Griffin", " %,d/900k XP".format(Locale.ROOT, 16_350_000L - griffin.kind.start(PetTier.LEGENDARY, griffin.level)))
        tracker.actionBar("+100 Combat (1,000/5,000)")
        widget.read(lines.map(Tinted::of))
        assertTrue(widget.late)
        now += 6_000L
        widget.read(lines.map(Tinted::of))
        assertFalse(widget.late)
        assertEquals(16_350_000.0, tracker.current!!.xp, 0.01)
    }

    @Test
    fun correctsAGuessThatIsTooHighWhileXpKeepsComing() {
        tracker.taming(50)
        for (i in 1..60) {
            now += 1_000L
            tracker.actionBar("+100 Combat (${1_000 + i * 100}/50,000)")
            griffinTab(16_350_000.0 + i * 100)
            assertTrue(tracker.current!!.xp - (16_350_000.0 + i * 100) < 1_000.0) { "Step $i: ${tracker.current!!.xp}" }
        }
        now += 6_000L
        griffinTab(16_356_000.0)
        assertEquals(16_356_000.0, tracker.current!!.xp, 0.01)
        assertEquals("a", tracker.current?.uuid)
    }

    @Test
    fun keepsTheLastGainsOnTopOfACorrection() {
        tracker.actionBar("+100 Combat (1,000/5,000)")
        griffinTab(16_349_000.0)
        assertEquals(16_349_100.0, tracker.current!!.xp, 0.01)
        griffinTab(16_349_000.0)
        assertEquals(16_349_100.0, tracker.current!!.xp, 0.01)
        griffinTab(16_349_100.0)
        assertEquals(16_349_100.0, tracker.current!!.xp, 0.01)
    }

    @Test
    fun takesARoundedXpOnlyWhenItIsFarOff() {
        val start = griffin.kind.start(PetTier.LEGENDARY, griffin.level).toDouble()
        val name = "\u00a77[Lvl ${griffin.level}] \u00a76Griffin"
        tracker.exact(griffin.copy(xp = start + 5_650.0), true)
        now += 10_000L
        tab(name, "5.6k/900k XP (1%)")
        assertEquals(start + 5_650.0, tracker.current!!.xp, 0.01)
        tab(name, "9.6k/900k XP (1%)")
        assertEquals(start + 9_600.0, tracker.current!!.xp, 0.01)
        tab(name, "5.6k/900k XP (1%)")
        assertEquals(start + 5_600.0, tracker.current!!.xp, 0.01)
    }

    @Test
    fun keepsThePetWhenTheTabStillHasTheLevelBefore() {
        val level = griffin.level
        val next = griffin.kind.start(PetTier.LEGENDARY, level + 1)
        tracker.exact(griffin.copy(xp = next - 50.0), true)
        now += 10_000L
        tracker.actionBar("+100 Combat (1,000/5,000)")
        now += 500L
        griffinTab(next - 50.0, level)
        assertEquals("a", tracker.current?.uuid)
        assertEquals(level + 1, tracker.current?.level)
        assertEquals("FOUR_EYED_FISH", tracker.current?.item)
    }

    @Test
    fun keepsTheLevelFromTheChatWhileTheTabHangsBehind() {
        val next = griffin.level + 1
        tracker.chat(Tinted.of("\u00a7aYour \u00a76Griffin \u00a7aleveled up to level $next!")) { emptyList() }
        griffinTab(16_350_000.0)
        assertEquals("a" to next, tracker.current?.let { it.uuid to it.level })
    }

    @Test
    fun findsAPetWhoseSavedLevelIsBehind() {
        val level = wolf.level + 1
        tracker.chat(Tinted.of("\u00a7cAutopet \u00a7eequipped your \u00a77[Lvl $level] \u00a76Wolf\u00a7e! \u00a7a\u00a7lVIEW RULE")) { emptyList() }
        assertEquals("b" to level, tracker.current?.let { it.uuid to it.level })
        tracker.exact(griffin, true)
        now += 10_000L
        tab("\u00a77[Lvl ${level + 1}] \u00a76Wolf", "5/900k XP (1%)")
        assertEquals("b" to level + 1, tracker.current?.let { it.uuid to it.level })
    }

    @Test
    fun doesNotGuessBetweenTwoPetsWithAnOlderLevel() {
        tracker.add(wolf.copy(xp = 5_000.0, uuid = "c"))
        tab("\u00a77[Lvl ${wolf.level + 1}] \u00a76Wolf", "5/900k XP (1%)")
        assertEquals("WOLF", tracker.current?.id)
        assertNull(tracker.current?.uuid)
    }

    @Test
    fun givesNoXpForSkillsWithoutPets() {
        tracker.actionBar("+100 Runecrafting (100/500)")
        tracker.actionBar("+100 Social (100/500)")
        assertEquals(16_350_000.0, tracker.current!!.xp, 0.01)
    }

    @Test
    fun followsAutopet() {
        tracker.chat(Tinted.of("\u00a7cAutopet \u00a7eequipped your \u00a77[Lvl ${wolf.level}] \u00a76Wolf\u00a7e! \u00a7a\u00a7lVIEW RULE")) {
            listOf(Tinted.of("\u00a7aWhen:"), Tinted.of("\u00a77On mob spawn"))
        }
        assertEquals("b", tracker.current?.uuid)
        tab("\u00a77[Lvl ${griffin.level}] \u00a76Griffin", "5 XP")
        assertEquals("b", tracker.current?.uuid)
        tracker.actionBar("+100 Combat (1,000/5,000)")
        assertEquals(16_350_100.0, tracker.box.pets.getValue("a").xp, 0.01)
        tracker.actionBar("+100 Combat (1,100/5,000)")
        assertEquals(1_000_100.0, tracker.current!!.xp, 0.01)
    }

    @Test
    fun raisesTheLevel() {
        val next = griffin.level + 1
        tracker.chat(Tinted.of("\u00a7aYour \u00a76Griffin \u00a7aleveled up to level $next!")) { emptyList() }
        assertEquals(next, tracker.current?.level)
    }

    @Test
    fun clicksAndRemoves() {
        tracker.click(wolf, false)
        assertEquals("b", tracker.current?.uuid)
        tracker.click(wolf, false)
        assertNull(tracker.current)
        tracker.click(griffin, true)
        assertNull(tracker.box.pets["a"])
    }

    @Test
    fun showsAPetItHasNeverSeen() {
        assertEquals(PetWidget.BARE, tab("\u00a77[Lvl 100] \u00a75Bee", "MAX LEVEL"))
        assertEquals("BEE" to 100, tracker.current?.let { it.id to it.level })
        assertNull(tracker.current?.uuid)
    }

    @Test
    fun countsOverflowFromShortXpAfterMaxLevel() {
        val name = "\u00a77[Lvl 100] \u00a76Griffin"
        tab(name, "MAX LEVEL")
        assertEquals(100, PetProgress(tracker.current!!, true).level)
        tab(name, "+37.8M XP")
        assertEquals(120, PetProgress(tracker.current!!, true).level)
        tab(name, "+37,734,000 XP")
        tab(name, "+37.8M XP")
        tab(name, "MAX LEVEL")
        assertEquals(0.0, PetProgress(tracker.current!!, true).xp)
        assertEquals(120, PetProgress(tracker.current!!, true).level)
        assertEquals(100, tracker.current!!.level)
    }

    @Test
    fun overflowXpCountsLevelsWithAnOptionalOverride() {
        val xp = mapOf("petXp" to mapOf("petOverflow" to "true"))
        val level = mapOf("petName" to mapOf("petEndless" to "true"))
        assertEquals(false, PetLooks.overflowLevels(emptyMap()))
        assertEquals(true, PetLooks.overflowLevels(xp))
        assertEquals(true, PetLooks.overflowLevels(level))
        assertEquals(false, PetLooks.overflowLevels(xp + ("petName" to mapOf("petEndless" to "false"))))
    }

    @Test
    fun followsAnEmptyWidget() {
        PetTab(tracker).read(listOf("Pet:", " No pet selected").map(Tinted::of))
        assertNull(tracker.current)
        assertEquals(PetWidget.MISSING, PetTab(tracker).read(listOf(Tinted.of("Area: Hub"))))
    }

    @Test
    fun changesTheItem() {
        tracker.chat(Tinted.of("\u00a7aYour pet is now holding \u00a7r\u00a76Tier Boost\u00a7r\u00a7a.")) { emptyList() }
        assertEquals(PetCatalog.TIER_BOOST, tracker.current?.item)
    }

    @Test
    fun findsADragonWhoseStarHasAnotherColor() {
        val dragon = Pet("GOLDEN_DRAGON", PetTier.LEGENDARY, 300_000_000.0, mark = "4", icon = "skin", uuid = "d")
        tracker.exact(dragon, false)
        tracker.chat(Tinted.of("\u00a7cAutopet \u00a7eequipped your \u00a77[Lvl 200] \u00a76[122\u2726] Golden Dragon\u00a7e! \u00a7a\u00a7lVIEW RULE")) { emptyList() }
        assertEquals("d", tracker.current?.uuid)
        assertEquals("skin", tracker.current?.icon)
        assertEquals("4", tracker.current?.mark)
    }
}
