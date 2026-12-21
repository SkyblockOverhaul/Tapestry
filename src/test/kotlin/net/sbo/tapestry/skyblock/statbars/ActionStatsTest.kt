package net.sbo.tapestry.skyblock.statbars

import net.minecraft.network.chat.Component
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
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
}
