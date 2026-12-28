package net.sbo.tapestry.skyblock.statbars.stat

import net.minecraft.network.chat.Component
import net.sbo.tapestry.skyblock.statbars.ExtraFields
import net.sbo.tapestry.skyblock.statbars.view.StatAlarm
import net.sbo.tapestry.skyblock.statbars.view.StatMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ActionStatsTest {
    @Test
    fun keepsAllFiveStatsAcrossNotificationsAndPartialMessages() {
        val peaks = SessionPeaks()
        val stats = ActionStats(peaks, ExtraFields(mutableListOf()))

        val full = Component.literal("1,200/1,200\u2764   450\u2748 Defense   800/1,000\u270e Mana   200\u02ac   120/124\u2668")
        assertNull(stats.parse(full))
        for (stat in Stat.entries) assertNotNull(stats.readings[stat.ordinal])

        val bits = Component.literal("+100 Bits!")
        assertEquals(bits, stats.parse(bits))
        for (stat in Stat.entries) assertNotNull(stats.readings[stat.ordinal])

        val notice = Component.literal("1,150/1,200\u2764   NOT ENOUGH MANA")
        assertEquals("NOT ENOUGH MANA", stats.parse(notice)?.string)
        assertEquals(1150f, stats.readings[Stat.HEALTH.ordinal]?.current)
        assertEquals(450f, stats.readings[Stat.DEFENSE.ordinal]?.current)
        assertEquals(800f, stats.readings[Stat.MANA.ordinal]?.current)
        assertEquals(200f, stats.readings[Stat.OVERFLOW.ordinal]?.current)
        assertEquals(120f, stats.readings[Stat.VITALITY.ordinal]?.current)
    }

    @Test
    fun cutsWithoutKeepingElements() {
        val left = Component.literal("1,150/1,200❤   Mithril Powder")
        assertEquals("Mithril Powder", ActionStats(SessionPeaks(), cuts = true).parse(left)?.string)
        assertSame(left, ActionStats(SessionPeaks()).parse(left))
    }

    @Test
    fun knowsWhenAMessageHasNoStats() {
        val stats = ActionStats(SessionPeaks())
        stats.parse(Component.literal("1,150/1,200❤"))
        assertTrue(stats.hit)
        stats.parse(Component.literal("Mithril Powder"))
        assertFalse(stats.hit)
    }

    @Test
    fun defenseIsNeverABar() {
        val formats = Stat.entries.associate { it.name to "BOTH" }
        assertEquals(StatMode.TEXT, StatMode.of(Stat.DEFENSE, formats))
        for (stat in Stat.entries - Stat.DEFENSE) assertEquals(StatMode.BOTH, StatMode.of(stat, formats))
    }

    @Test
    fun alarmWaitsAndTellsOnce() {
        val alarm = StatAlarm()
        assertFalse(alarm.due(1000, null))
        assertFalse(alarm.due(1000 + StatAlarm.PATIENCE, 900 + StatAlarm.PATIENCE))
        alarm.reset()
        assertFalse(alarm.due(5000, null))
        assertFalse(alarm.due(4999 + StatAlarm.PATIENCE, null))
        assertTrue(alarm.due(5000 + StatAlarm.PATIENCE, null))
        assertFalse(alarm.due(9000 + StatAlarm.PATIENCE, null))
    }
}
