package net.sbo.tapestry.skyblock.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlaceholderTest {
    @Test
    fun fillsKnownValuesOnly() {
        assertEquals("Purse 12,345 {typo}", Placeholder.fill("Purse {purse} {typo}") { it.sample })
        assertEquals("$1 costs 12,345", Placeholder.fill("$1 costs {purse}") { it.sample })
        val plain = "No value"
        assertSame(plain, Placeholder.fill(plain) { it.sample })
    }

    @Test
    fun knowsLiveTexts() {
        assertTrue(Placeholder.isLive("a {ping}"))
        assertFalse(Placeholder.isLive("a {typo}"))
        assertFalse(Placeholder.isLive("a"))
    }
}
