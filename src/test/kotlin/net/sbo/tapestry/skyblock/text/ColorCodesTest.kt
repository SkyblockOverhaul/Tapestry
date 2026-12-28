package net.sbo.tapestry.skyblock.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ColorCodesTest {
    @Test
    fun paintsOnlyRealCodes() {
        assertEquals("\u00a7aHi \u00a7lyou", ColorCodes.paint("&aHi &lyou"))
        assertEquals("R&D & more &z", ColorCodes.paint("R&D & more &z"))
        assertEquals("rock&roll", ColorCodes.paint("rock&&roll"))
    }

    @Test
    fun knowsAnOpenCode() {
        assertTrue(ColorCodes.endsWithCode("Purse &6"))
        assertFalse(ColorCodes.endsWithCode("Purse"))
        assertFalse(ColorCodes.endsWithCode("&&"))
    }
}
