package net.sbo.tapestry.skyblock.statbars

import net.sbo.tapestry.skyblock.statbars.stat.Extra
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExtraPatternTest {
    @Test
    fun findsRiftTimeWithTheOldAndTheNewIcon() {
        for (icon in listOf("\u0444", "\ue020")) for (time in listOf("12m30s", "45s")) {
            val match = Extra.RIFT_TIME.pattern.matcher("100/100  $time$icon Left  50/50")
            assertTrue(match.find())
            assertEquals("$time$icon Left", match.group())
            assertTrue(Extra.RIFT_TIME.marker in match.group())
        }
    }
}
