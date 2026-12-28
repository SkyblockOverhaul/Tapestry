package net.sbo.tapestry

import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.data.HudTemplate
import net.sbo.tapestry.editor.move.SnapAxis
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.skyblock.scoreboard.TabSections
import net.sbo.tapestry.skyblock.statbars.ExtraFields
import net.sbo.tapestry.skyblock.statbars.stat.ActionStats
import net.sbo.tapestry.skyblock.statbars.stat.SessionPeaks
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Measures core parsing, snapping and template hot paths to catch performance regressions. */
class PerformanceTest {
    @Test
    fun hotPathsStayWithinMicrosecondBudgets() {
        val peaks = SessionPeaks()
        val stats = ActionStats(peaks, ExtraFields(mutableListOf()))
        val msg = Component.literal("6,563/6,188\u2764   1,420\u2748 Defense   3,200/3,400\u270e Mana   450\u02ac   120/124\u2668")
        repeat(2_000) { stats.parse(msg) }
        val statNanos = measure(10_000) { stats.parse(msg) }

        val h = SnapAxis()
        val v = SnapAxis()
        h.begin(960, 30, 0.5f)
        v.begin(540, 30, 0.5f)
        for (i in 0 until 30) {
            h.add(i % 6 * 140f + 10f, 100f)
            v.add(i / 6 * 90f + 10f, 30f)
        }
        repeat(2_000) { h.resolve(275f, 100f, 100f, 30f, v, snap = true, grid = true, gridOnly = false) }
        val snapNanos = measure(10_000) { h.resolve(275f, 100f, 100f, 30f, v, snap = true, grid = true, gridOnly = false) }

        val tabLines = buildList {
            add("Profile: Apple")
            add("Bank: 1.2B / 250M")
            add("Pet: [Lvl 200] Golden Dragon")
            add("Mayor: Diana")
            add("- Mythological Ritual")
            add("Party: 4 Members")
            add("Party Leader: Alex")
            repeat(73) { add("Player$it") }
        }
        repeat(1_000) { TabSections.parse(tabLines) }
        val tabNanos = measure(5_000) { TabSections.parse(tabLines) }

        val line = "Purse: 123,456,789 (+25,000)"
        repeat(2_000) { LineFormat.compact(line); LineFormat.clock("7:30pm"); LineFormat.eventPriority("Jacob's Contest 12m") }
        val formatNanos = measure(10_000) {
            LineFormat.compact(line)
            LineFormat.clock("7:30pm")
            LineFormat.eventPriority("Jacob's Contest 12m")
        }

        val elements = (1..20).associate { "tapestry:elem-$it" to HudLayout(offsetX = it * 10f, offsetY = it * 5f) }
        val template = HudTemplate(HudTemplate.VERSION, EditorSettings(grid = true), elements)
        repeat(200) { HudTemplate.decode(template.code()) }
        val templateNanos = measure(1_000) { HudTemplate.decode(template.code()) }

        logger.info(
            "PERF ActionStats.parse=${statNanos / 1000.0}us " +
                "SnapAxis.resolve(30)=${snapNanos / 1000.0}us " +
                "TabSections.parse(80)=${tabNanos / 1000.0}us " +
                "LineFormat=${formatNanos / 1000.0}us " +
                "HudTemplate.roundTrip=${templateNanos / 1000.0}us"
        )
        assertTrue(statNanos < 250_000L, "ActionStats.parse too slow: ${statNanos}ns")
        assertTrue(snapNanos < 100_000L, "SnapAxis.resolve too slow: ${snapNanos}ns")
        assertTrue(tabNanos < 500_000L, "TabSections.parse too slow: ${tabNanos}ns")
        assertTrue(formatNanos < 100_000L, "LineFormat too slow: ${formatNanos}ns")
        assertTrue(templateNanos < 5_000_000L, "HudTemplate round-trip too slow: ${templateNanos}ns")
    }

    private inline fun measure(iterations: Int, block: () -> Unit): Long {
        val start = System.nanoTime()
        repeat(iterations) { block() }
        return (System.nanoTime() - start) / iterations
    }
}
