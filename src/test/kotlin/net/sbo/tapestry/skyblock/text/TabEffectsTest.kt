package net.sbo.tapestry.skyblock.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class TabEffectsTest {
    private val times = TabEffects.parse(listOf(
        "Active Effects: (4)", " God Potion: 4d", " \u00a7aSmoldering Polarization I: \u00a7f58m", "     Mushed Glowy Tonic I 1h 43m",
        " Repellent: MAX (12s)", " Century Cakes: 35h (14/20)", " Beacon: INACTIVE", "[321] Player", " Purse: 1,234"
    ))

    @Test
    fun readsTheTimes() {
        assertEquals("4d", TabEffects.find(times, "god potion"))
        assertEquals("58m", TabEffects.find(times, "Smoldering Polarization"))
        assertEquals("1h 43m", TabEffects.find(times, " glowy "))
        assertEquals("12s", TabEffects.find(times, "repellent"))
        assertEquals("35h", TabEffects.find(times, "century"))
        assertEquals(5, times.size)
        assertNull(TabEffects.find(times, "wisp"))
    }
}
