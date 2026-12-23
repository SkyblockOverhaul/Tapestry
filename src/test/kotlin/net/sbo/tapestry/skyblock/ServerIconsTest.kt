package net.sbo.tapestry.skyblock

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ServerIconsTest {
    @Test
    fun everyIconFileExists() {
        for (file in ServerIcons.files) assertNotNull(javaClass.getResource("/assets/" + file.replace(':', '/')), file)
    }

    @Test
    fun splitsKnownIconsAndKeepsUnknownOnes() {
        assertEquals(
            listOf("tapestry:icons/glyph/strength.svg" to true, "1518" to false),
            ServerIcons.split("\uE00D1518")
        )
        assertEquals(listOf("5d " to false, "tapestry:icons/glyph/tracking.svg" to true, " Tracking" to false), ServerIcons.split("5d \uE077 Tracking"))
        assertEquals(listOf("\uE0FF80" to false), ServerIcons.split("\uE0FF80"))
    }

    @Test
    fun autoFollowsTheFont() {
        assertTrue(ServerIcons.smooth(null, null))
        assertFalse(ServerIcons.smooth(ServerIcons.AUTO, "minecraft"))
        assertTrue(ServerIcons.smooth("vector", "minecraft"))
        assertFalse(ServerIcons.smooth("pixel", "inter"))
    }
}
