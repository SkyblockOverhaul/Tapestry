package net.sbo.tapestry.skyblock.statbars.stat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class EffectiveHealthTest {
    private val effective = EffectiveHealth()

    @Test
    fun countsDefense() {
        val health = Reading("1,500/2,000", 1500f, 2000f)
        assertEquals("1,500/2,000", effective.of(health, 0f).text)
        assertEquals("3,000/4,000", effective.of(health, 100f).text)
        val strong = effective.of(health, 900f)
        assertEquals(15_000f, strong.current)
        assertEquals(20_000f, strong.maximum)
        assertSame(strong, effective.of(health, 900f))
    }

    @Test
    fun keepsAbsorption() {
        val reading = effective.of(Reading("2,500/2,000", 2500f, 2000f), 300f)
        assertEquals("10,000/8,000", reading.text)
    }
}
