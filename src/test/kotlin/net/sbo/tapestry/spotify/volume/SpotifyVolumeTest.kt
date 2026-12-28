package net.sbo.tapestry.spotify.volume

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpotifyVolumeTest {
    private val sent = ArrayList<Int>()
    private val volume = SpotifyVolume { sent += it }

    @Test
    fun stepsStayBetweenSilentAndFull() {
        volume.follow(1000, 97)
        volume.step(1000, 5)
        volume.step(1000, 5)
        assertEquals(100, volume.level)
        assertEquals(listOf(100), sent)
    }

    @Test
    fun muteGoesBackToTheOldVolume() {
        volume.follow(1000, 40)
        volume.mute(1000)
        assertEquals(0, volume.level)
        volume.mute(1100)
        assertEquals(40, volume.level)
    }

    @Test
    fun ownChangeWinsUntilTheSystemKnowsIt() {
        volume.follow(1000, 40)
        volume.set(1000, 80)
        assertFalse(volume.follow(1200, 40))
        assertEquals(80, volume.level)
        assertTrue(volume.follow(9000, 30))
        assertEquals(30, volume.level)
    }

    @Test
    fun nothingHappensWithoutAVolume() {
        volume.step(1000, 5)
        volume.mute(1000)
        assertNull(volume.level)
        assertTrue(sent.isEmpty())
    }
}
