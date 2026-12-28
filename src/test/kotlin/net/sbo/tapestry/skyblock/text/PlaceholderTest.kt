package net.sbo.tapestry.skyblock.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlaceholderTest {
    @Test
    fun fillsKnownValuesOnly() {
        assertEquals("Purse 12,345 {typo}", Placeholder.fill("Purse {purse} {typo}") { value, _ -> value.sample })
        assertEquals("$1 costs 12,345", Placeholder.fill("$1 costs {purse}") { value, _ -> value.sample })
        val plain = "No value"
        assertSame(plain, Placeholder.fill(plain) { value, _ -> value.sample })
    }

    @Test
    fun knowsLiveTexts() {
        assertTrue(Placeholder.isLive("a {ping}"))
        assertFalse(Placeholder.isLive("a {typo}"))
        assertFalse(Placeholder.isLive("a"))
    }

    @Test
    fun passesTheNameOfAnEffect() {
        assertEquals("Tonic glowy tonic", Placeholder.fill("Tonic {effect:glowy tonic}") { _, detail -> detail })
        assertEquals("{effect} {purse:a}", Placeholder.fill("{effect} {purse:a}") { value, _ -> value.sample })
        assertTrue(Placeholder.entries.all { Placeholder.isLive(it.token) })
    }
}
