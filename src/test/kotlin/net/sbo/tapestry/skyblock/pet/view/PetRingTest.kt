package net.sbo.tapestry.skyblock.pet.view

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PetRingTest {
    private val ring = PetRing(3.2f)

    private fun picture(shape: String) = """data:image/svg+xml,<svg xmlns="http://www.w3.org/2000/svg" width="48" height="48" viewBox="0 0 48 48">""" +
        """<$shape fill="none" stroke="currentColor" stroke-width="3.2"/></svg>"""

    @Test
    fun fillsFromTheTop() {
        val arcs = mapOf(
            1 to "M24.00 1.60A22.4 22.4 0 0 1 25.41 1.64",
            50 to "M24.00 1.60A22.4 22.4 0 0 1 24.00 46.40",
            51 to "M24.00 1.60A22.4 22.4 0 1 1 22.59 46.36"
        )
        for ((level, arc) in arcs) assertEquals(picture("""path stroke-linecap="round" d="$arc""""), ring.src(level))
        assertEquals(picture("""circle cx="24.0" cy="24.0" r="22.4""""), ring.src(100))
    }
}
