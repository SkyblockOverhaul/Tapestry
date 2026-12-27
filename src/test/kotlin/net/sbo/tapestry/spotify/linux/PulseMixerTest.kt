package net.sbo.tapestry.spotify.linux

import net.sbo.tapestry.spotify.linux.PulseMixer.Stream
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PulseMixerTest {
    private fun sound(id: Int, name: String, volume: Int, mute: String = "no") = """
        Sink Input #$id
        	Driver: PipeWire
        	Mute: $mute
        	Volume: front-left: 45875 /  $volume% / -9.29 dB,   front-right: 45875 /  $volume% / -9.29 dB
        	        balance 0.00
        	Properties:
        		application.name = "$name"
        		media.name = "audio stream"
    """.trimIndent() + "\n"

    @Test
    fun findsOnlyTheApp() {
        val text = sound(41, "Firefox", 20) + sound(42, "spotify", 70) + sound(43, "Minecraft", 100)
        assertEquals(listOf(Stream("42", 70)), PulseMixer.parse(text, "spotify"))
    }

    @Test
    fun readsMutedAndTooLoudSounds() {
        assertEquals(listOf(Stream("7", 0), Stream("8", 100)), PulseMixer.parse(sound(7, "Spotify", 50, "yes") + sound(8, "Spotify", 130), "spotify"))
    }

    @Test
    fun nothingPlays() {
        assertEquals(emptyList<Stream>(), PulseMixer.parse("", "spotify"))
    }
}
