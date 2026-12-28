package net.sbo.tapestry

import java.nio.file.Files
import java.nio.file.Path
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.move.SnapAxis
import net.sbo.tapestry.library.LibraryFiles
import net.sbo.tapestry.skyblock.scoreboard.BankTracker
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.scoreboard.TabSections
import net.sbo.tapestry.skyblock.statbars.stat.ActionStats
import net.sbo.tapestry.skyblock.statbars.stat.SessionPeaks
import net.sbo.tapestry.skyblock.statbars.stat.Stat
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class EdgeCaseTest {
    @Test
    fun snapAxisHandlesCenterNeighborAndEqualSpacing() {
        val h = SnapAxis()
        val v = SnapAxis()
        h.begin(1000, 3, 1f)
        v.begin(600, 3, 1f)
        h.add(100f, 80f)
        v.add(200f, 30f)
        h.add(220f, 80f)
        v.add(200f, 30f)

        val afterRight = h.resolve(338f, 80f, 200f, 30f, v, snap = true, grid = false, gridOnly = false)
        assertEquals(340f, afterRight, 0.01f)
        assertTrue(h.spaced)

        val centerScreen = h.resolve(462f, 80f, 50f, 30f, v, snap = true, grid = false, gridOnly = false)
        assertEquals(460f, centerScreen, 0.01f)
        assertTrue(h.aligned(centerScreen, 80f))
    }

    @Test
    fun textureCopySanitizesMissingExtensionsAndDeduplicates(@TempDir temp: Path) {
        val srcDir = temp.resolve("src")
        val destDir = temp.resolve("dest")
        Files.createDirectories(srcDir)
        val first = srcDir.resolve("noext")
        val second = srcDir.resolve("bad@name#1.PNG")
        val third = srcDir.resolve("different.PNG")
        Files.write(first, byteArrayOf(1, 2, 3, 4))
        Files.write(second, byteArrayOf(1, 2, 3, 4))
        Files.write(third, byteArrayOf(9, 8, 7, 6))

        val stored1 = LibraryFiles.copyInto(destDir, first, "noext")
        assertEquals("noext.png", stored1)

        val stored2 = LibraryFiles.copyInto(destDir, second, "bad@name#1.PNG")
        assertEquals("bad_name_1.png", stored2)

        val dedup = LibraryFiles.copyInto(destDir, second, "bad@name#1.PNG")
        assertEquals(stored2, dedup)

        val renamed = LibraryFiles.copyInto(destDir, third, "bad@name#1.PNG")
        assertEquals("bad_name_1-2.png", renamed)
    }

    @Test
    fun elementLookSkipsUnknownPropertiesAndCachesRevision() {
        val look = ElementLook(Looks.stat)
        val initial = mapOf(Looks.FRAME to mapOf(StyleProp.WIDTH.key to "110", "obsoleteKey" to "999"))
        assertTrue(look.update(initial))
        val rev = look.revision
        assertFalse(look.update(initial))
        assertEquals(rev, look.revision)
        val css = look.css(Looks.FRAME)
        assertTrue("width: 110px;" in css)
        assertFalse("999" in css)
    }

    @Test
    fun stripFormattingAndTabParsingHandleSectionCodesAndTrailingMarker() {
        assertEquals("Plain text", LineFormat.stripFormatting("Plain text"))
        assertEquals("Bank: 1.2B", LineFormat.stripFormatting("\u00a76Bank: \u00a7e1.2B"))
        assertEquals("End\u00a7", LineFormat.stripFormatting("\u00a7aEnd\u00a7"))

        val parsed = TabSections.parse(listOf("\u00a76Bank: \u00a7e250M", "Player1", "\u00a7eMayor: \u00a7dDiana", "  - Mythological Ritual"))
        assertEquals(listOf("Bank: 250M"), parsed[Section.BANK])
        assertEquals(listOf("Mayor: Diana", "- Mythological Ritual"), parsed[Section.MAYOR])
    }

    @Test
    fun bankTrackerAndActionStatsKeepStateAcrossNotices() {
        BankTracker.reset()
        assertTrue(BankTracker.fromTab("Bank: 500M"))
        assertEquals("Bank: 500M", BankTracker.line())
        assertTrue(BankTracker.onChat("\u00a7aYou deposited 10M coins! You now have 510M coins in your account!"))
        assertEquals("Bank: 510M", BankTracker.line())
        assertTrue(BankTracker.onChat("\u00a7aDeposited 1M coins! There's now 1M coins in the account!"))
        assertEquals("Bank: 1M", BankTracker.line())
        assertEquals("Purse: 47.8M", LineFormat.compact("Purse: 47,770,243"))
        assertEquals("Bank: 1M / 1.4M", LineFormat.compact("Bank: 1,000,000.8 / 1,356,353.1"))
        BankTracker.reset()
        assertNull(BankTracker.line())

        val stats = ActionStats(SessionPeaks())
        stats.parse(Component.literal("6,563.5/6,188\u2764   1,420\u2748 Defense   3,200/3,400\u270e Mana   450\u02ac   120/124\u2668"))
        assertEquals(6563.5f, stats.readings[Stat.HEALTH.ordinal]?.current)
        assertEquals(6188f, stats.readings[Stat.HEALTH.ordinal]?.maximum)
        assertEquals("6,563.5/6,188", stats.readings[Stat.HEALTH.ordinal]?.text)
        assertEquals(1420f, stats.readings[Stat.DEFENSE.ordinal]?.current)
        assertEquals(450f, stats.readings[Stat.OVERFLOW.ordinal]?.current)

        stats.parse(Component.literal("6,563.5/6,188\u2764   +100 Bits!   NOT ENOUGH MANA!"))
        assertEquals(3200f, stats.readings[Stat.MANA.ordinal]?.current)
        assertEquals(450f, stats.readings[Stat.OVERFLOW.ordinal]?.current)
        assertEquals(120f, stats.readings[Stat.VITALITY.ordinal]?.current)
    }

    @Test
    fun smallElementsReachTheScreenCenter() {
        val h = SnapAxis()
        val v = SnapAxis()
        h.begin(427, 1, 0.5f)
        v.begin(240, 1, 0.5f)
        h.add(121f, 183f)
        v.add(218f, 22f)
        var x = 0f
        for (raw in 180..205) x = h.resolve(raw.toFloat(), 12f, 100f, 12f, v, true, false, false)
        assertEquals(207.5f, x)
        assertTrue(h.centered)
    }
}
