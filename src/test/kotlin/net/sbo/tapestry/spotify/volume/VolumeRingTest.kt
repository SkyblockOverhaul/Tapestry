package net.sbo.tapestry.spotify.volume

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class VolumeRingTest {
    @Test
    fun spansThreeQuarters() {
        val arcs = mapOf(
            1 to "M4.65 19.35A10.4 10.4 0 0 1 4.31 19.00",
            66 to "M4.65 19.35A10.4 10.4 0 0 1 19.12 4.42",
            67 to "M4.65 19.35A10.4 10.4 0 1 1 19.47 4.76",
            100 to "M4.65 19.35A10.4 10.4 0 1 1 19.35 19.35"
        )
        for ((level, arc) in arcs) {
            val picture = """data:image/svg+xml,<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24">""" +
                """<path fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" d="$arc"/></svg>"""
            assertEquals(picture, VolumeRing.src(level))
        }
    }
}
