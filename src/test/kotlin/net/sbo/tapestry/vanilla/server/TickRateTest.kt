package net.sbo.tapestry.vanilla.server

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TickRateTest {
    private val second = 1_000_000_000L

    private fun filled(seconds: Double, step: Long = 20): TickRate = TickRate().apply {
        for (i in 0..10) add(1000 + i * step, (i * seconds * second).toLong())
    }

    @Test
    fun measuresTheServer() {
        assertEquals(200, filled(1.0).tenths(10 * second))
        assertEquals(100, filled(2.0).tenths(20 * second))
        assertEquals(195, filled(1.0256).tenths((10.256 * second).toLong()))
    }

    @Test
    fun countsPacketsWithoutGameTime() {
        assertEquals(200, filled(1.0, 0).tenths(10 * second))
        assertEquals(100, filled(2.0, -5000).tenths(20 * second))
    }

    @Test
    fun fallsWhileTheServerHangs() {
        val rate = filled(1.0)
        assertEquals(200, rate.tenths(11 * second))
        assertEquals(80, rate.tenths(20 * second))
    }

    @Test
    fun startsEmptyAndIgnoresExtraPackets() {
        val rate = TickRate()
        rate.add(0, 0)
        assertEquals(-1, rate.tenths(second))
        rate.add(0, second / 10)
        assertEquals(-1, rate.tenths(second))
        rate.add(20, second)
        assertEquals(200, rate.tenths(second))
        rate.reset()
        assertEquals(-1, rate.tenths(second))
    }
}
