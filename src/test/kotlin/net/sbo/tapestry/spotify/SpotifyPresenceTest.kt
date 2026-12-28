package net.sbo.tapestry.spotify

import net.sbo.tapestry.spotify.SpotifyPresence.Phase
import net.sbo.tapestry.spotify.view.SpotifyView
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class SpotifyPresenceTest {
    private val presence = SpotifyPresence()

    private fun at(now: Long, wanted: Boolean, stay: Long? = null, hold: Boolean = false): Phase {
        presence.update(now, wanted, stay, hold, true)
        return presence.phase
    }

    @Test
    fun comesAndGoes() {
        assertEquals(Phase.GONE, at(1, false))
        assertEquals(Phase.COMING, at(10, true))
        assertEquals(Phase.SHOWN, at(500, true))
        assertEquals(Phase.SHOWN, at(1000, false))
        assertEquals(Phase.LEAVING, at(2600, false))
        assertEquals(Phase.GONE, at(3000, false))
    }

    @Test
    fun staysThroughTheGapBetweenTwoSongs() {
        at(10, true)
        at(500, true)
        assertFalse(presence.update(1000, false, null, false, true))
        assertFalse(presence.update(1800, true, null, false, true))
        assertFalse(presence.update(2900, false, null, false, true))
        assertEquals(Phase.SHOWN, presence.phase)
    }

    @Test
    fun showsForAWhileAfterANewSong() {
        presence.wake(10)
        assertEquals(Phase.COMING, at(10, true, 5000))
        assertEquals(Phase.SHOWN, at(500, true, 5000))
        assertEquals(Phase.LEAVING, at(5010, true, 5000))
        assertEquals(Phase.GONE, at(5400, true, 5000))
        assertEquals(Phase.COMING, at(6000, true, 5000, hold = true))
        presence.wake(7000)
        assertEquals(Phase.SHOWN, at(7000, true, 5000))
    }

    @Test
    fun writesTimes() {
        assertEquals("0:00", SpotifyView.clock(-5))
        assertEquals("1:23", SpotifyView.clock(83_900))
        assertEquals("1:02:03", SpotifyView.clock(3_723_000))
    }
}
