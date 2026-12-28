package net.sbo.tapestry.spotify.view

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CoverLooksTest {
    private val looks = CoverLooks()

    @Test
    fun keepsLookingForAMissingCover() {
        looks.start(0L)
        assertTrue(looks.due(0L))
        looks.done(9_000L, found = false)
        assertTrue(looks.due(9_001L))
        looks.done(60_000L, found = false)
        assertFalse(looks.due(61_000L))
        assertTrue(looks.due(63_000L))
    }

    @Test
    fun rarelyLooksAgainForAKnownOne() {
        looks.start(0L)
        looks.done(20_000L, found = true)
        assertFalse(looks.due(40_000L))
        assertEquals(true, looks.due(50_000L))
    }
}
