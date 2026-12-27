package net.sbo.tapestry.spotify.debug

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpotifyDebugTest {
    @Test
    fun keepsOnlyChangesAndTheLastResult() {
        SpotifyDebug.start()
        repeat(3) { SpotifyDebug.state("Song") { "A" } }
        SpotifyDebug.state("Song") { "B" }
        SpotifyDebug.result("Next song", "failed")
        SpotifyDebug.result("Next song", "ok")
        val record = SpotifyDebug.finish()
        assertEquals(listOf("Song: A", "Song: B", "Next song: failed", "Next song: ok"), record.lines.map { it.drop(9) })
        assertEquals(mapOf("Next song" to "ok"), record.tried)
    }

    @Test
    fun buildsNothingWhileItIsOff() {
        SpotifyDebug.start()
        SpotifyDebug.finish()
        var built = false
        SpotifyDebug.note { "x".also { built = true } }
        assertFalse(built)
    }

    @Test
    fun aLongRecordKeepsItsStart() {
        SpotifyDebug.start()
        repeat(2000) { i -> SpotifyDebug.note { "line $i" } }
        val lines = SpotifyDebug.finish().lines
        assertEquals(600, lines.size)
        assertTrue(lines.first().endsWith("line 0") && lines.last().endsWith("line 1999"))
    }

    @Test
    fun theReportDoesNotNameTheUser() {
        assertEquals("at ~/.config and /mnt/<user>/x", SpotifyReport.clean("at /home/tester/.config and /mnt/tester/x", "/home/tester", "tester"))
        assertEquals("a cat", SpotifyReport.clean("a cat", "/", "a"))
    }
}
