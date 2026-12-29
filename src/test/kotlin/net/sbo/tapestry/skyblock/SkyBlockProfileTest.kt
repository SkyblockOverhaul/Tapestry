package net.sbo.tapestry.skyblock

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SkyBlockProfileTest {
    @BeforeEach
    fun start() {
        SkyBlockProfile.follow("")
        SkyBlockProfile.follow("one")
    }

    @Test
    fun theChatAloneIsEnough() {
        SkyBlockProfile.chat("Welcome to Hypixel SkyBlock!")
        assertEquals("", SkyBlockProfile.name)
        SkyBlockProfile.chat("You are playing on profile: Apple (Co-op)")
        assertEquals("Apple", SkyBlockProfile.name)
        SkyBlockProfile.chat("Your profile was changed to: Kiwi")
        assertEquals("Kiwi", SkyBlockProfile.name)
    }

    @Test
    fun thePlayerListAloneIsEnough() {
        SkyBlockProfile.tab(" Apple")
        assertEquals("Apple", SkyBlockProfile.name)
        SkyBlockProfile.tab("")
        assertEquals("Apple", SkyBlockProfile.name)
        SkyBlockProfile.tab(" Kiwi (Co-op)")
        assertEquals("Kiwi", SkyBlockProfile.name)
    }

    @Test
    fun anOldPlayerListDoesNotUndoTheChat() {
        SkyBlockProfile.tab(" Apple")
        SkyBlockProfile.chat("Your profile was changed to: Kiwi")
        SkyBlockProfile.tab(" Apple")
        assertEquals("Kiwi", SkyBlockProfile.name)
        SkyBlockProfile.tab(" Kiwi")
        SkyBlockProfile.tab(" Pear")
        assertEquals("Pear", SkyBlockProfile.name)
    }

    @Test
    fun anotherAccountStartsWithoutAName() {
        SkyBlockProfile.tab(" Apple")
        assertFalse(SkyBlockProfile.follow("one"))
        assertEquals("Apple", SkyBlockProfile.name)
        assertTrue(SkyBlockProfile.follow("two"))
        assertEquals("", SkyBlockProfile.name)
        SkyBlockProfile.tab(" Apple")
        assertEquals("Apple", SkyBlockProfile.name)
    }
}
