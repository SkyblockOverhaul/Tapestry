package net.sbo.tapestry.skyblock

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IconStyleTest {
    @Test
    fun centersOnTheDigits() {
        assertEquals(4.5f, IconStyle.above(9, 8, false, null))
        assertEquals(5f, IconStyle.above(9, 8, true, "center"))
        assertEquals(4.5f, IconStyle.above(9, 0, false, "bottom"))
    }

    @Test
    fun movesTheIconAgainstTheText() {
        val center = IconStyle.above(12, 8, false, "center")
        assertTrue(IconStyle.above(12, 8, false, "top") < center)
        assertTrue(IconStyle.above(12, 8, false, "bottom") > center)
        assertEquals(IconStyle.above(6, 16, false, "center"), IconStyle.above(6, 16, false, "top"))
    }
}
