package net.sbo.tapestry.spotify.volume

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class VolumeKeeperTest {
    private val keeper = VolumeKeeper()

    @Test
    fun setsTheChosenVolumeAgainWhenASongStarts() {
        assertNull(keeper.look(1000, "a", true, 100))
        keeper.chose(30)
        assertNull(keeper.look(20_000, "a", true, 30))
        assertEquals(30, keeper.look(21_000, "b", true, 100))
        assertNull(keeper.look(22_000, "b", true, 31))
        assertEquals(30, keeper.look(23_000, "b", true, 100))
    }

    @Test
    fun alsoWhenTheVolumeChangesBeforeTheSong() {
        keeper.look(1000, "a", true, 100)
        keeper.chose(30)
        assertNull(keeper.look(20_000, "a", true, 100))
        assertEquals(30, keeper.look(21_000, "b", true, 100))
    }

    @Test
    fun aChangeFromOutsideStays() {
        keeper.look(1000, "a", true, 100)
        keeper.chose(30)
        assertNull(keeper.look(20_000, "a", true, 70))
        assertNull(keeper.look(23_000, "a", true, 70))
        assertNull(keeper.look(24_000, "b", true, 70))
    }

    @Test
    fun neverTouchesAVolumeNobodyChose() {
        assertNull(keeper.look(1000, "a", true, 60))
        assertNull(keeper.look(9000, "b", true, 100))
        assertNull(keeper.look(9500, null, false, null))
    }

    @Test
    fun givesBackTheVolumeFromBeforeTheFirstChange() {
        keeper.look(1000, "a", true, 80)
        assertNull(keeper.release())
        keeper.chose(30)
        keeper.look(9000, "a", true, 30)
        keeper.chose(50)
        assertEquals(80, keeper.release())
        assertNull(keeper.release())
    }

    @Test
    fun keepsAVolumeFromOutsideAtTheEnd() {
        keeper.look(1000, "a", true, 80)
        keeper.chose(30)
        keeper.look(9000, "a", true, 60)
        keeper.look(12_000, "a", true, 60)
        assertNull(keeper.release())
        keeper.chose(40)
        assertEquals(60, keeper.release())
    }
}
