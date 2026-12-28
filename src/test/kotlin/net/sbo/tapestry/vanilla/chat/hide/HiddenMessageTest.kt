package net.sbo.tapestry.vanilla.chat.hide

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HiddenMessageTest {
    @Test
    fun simpleTextsMatchTheWholeMessage() {
        val rule = HiddenMessage("You earned # coins (+#)")
        assertTrue(rule.matches("you earned 1,234.5 coins (+20k)"))
        assertFalse(rule.matches("You earned many coins (+2)"))
        assertFalse(rule.matches("Wow! You earned 5 coins (+2)"))
        assertTrue(HiddenMessage("*joined the lobby*").matches("[MVP+] Ann joined the lobby!"))
        assertTrue(HiddenMessage("Rank #1").matches("Rank #1"))
    }

    @Test
    fun suggestsATextForMessagesLikeThis() {
        val text = HiddenMessage.suggest("[MVP+] Ann_2 found 3 Gems (1,000 XP).", listOf("Ann_2", "XP"))
        assertEquals("[MVP+] * found # Gems (# XP).", text)
        assertTrue(HiddenMessage(text).matches("[MVP+] Bob found 12 Gems (7 XP)."))
        val long = HiddenMessage.suggest("a".repeat(900), emptyList())
        assertEquals(HiddenMessage.MAX_LENGTH, long.length)
        assertTrue(HiddenMessage(long).matches("a".repeat(900)))
    }

    @Test
    fun theRegexDoesTheSameAsTheText() {
        val regex = HiddenMessage(HiddenMessage.toRegex("[A] * got # (x)."), true)
        assertTrue(regex.matches("[A] Bob got 1,000 (x)."))
        assertFalse(regex.matches("[A] Bob got 1,000 (x)!"))
        assertTrue(HiddenMessage("gems?", true).matches("Three GEMS here"))
    }

    @Test
    fun refusesBadRules() {
        assertFalse(HiddenMessage("(", true).valid)
        assertTrue(HiddenMessage("* *").valid)
        for (all in listOf("*", "**")) assertTrue(HiddenMessage(all).everything)
        assertTrue(HiddenMessage(".*", true).everything)
        assertFalse(HiddenMessage("a*").everything)
    }

    @Test
    fun aSlowRegexNeverHangs() {
        assertFalse(HiddenMessage("(a+)+$", true).matches("a".repeat(200) + "b"))
    }

    @Test
    fun aRegexThatFailsOftenIsLeftOut() {
        val deep = HiddenMessage("(a|b|.)*zz", true)
        repeat(3) { assertFalse(deep.matches("x".repeat(60_000))) }
        assertTrue(deep.slow)
        assertFalse(HiddenMessage("a*b*c*", true).slow)
    }
}
