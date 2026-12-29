package net.sbo.tapestry.library.font

import java.nio.ByteBuffer
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GameFontTest {
    @Test
    fun edgesKeepTheFullTextColorWithOnlyAlphaVarying() {
        val mask = ByteBuffer.wrap(byteArrayOf(0, 64, -128, -1))
        val rgba = ByteBuffer.allocate(16)
        SmoothGlyph.copyCoverage(mask, 2, rgba, 0)
        assertArrayEquals(byteArrayOf(-1, -1, -1, 0, -1, -1, -1, 64, -1, -1, -1, -128, -1, -1, -1, -1), rgba.array())
    }

    @Test
    fun theBorderAroundALetterIsEmpty() {
        val rgba = ByteBuffer.allocate(4 * 3 * 4)
        SmoothGlyph.copyCoverage(ByteBuffer.wrap(byteArrayOf(-1, 64)), 2, rgba, 1)
        val alpha = List(12) { rgba.get(it * 4 + 3).toInt() }
        assertEquals(listOf(0, 0, 0, 0, 0, -1, 64, 0, 0, 0, 0, 0), alpha)
    }

    @Test
    fun boldAndShadowOffsetsLandOnScreenPixels() {
        for (scale in 1..8) {
            val pixels = SmoothGlyph.strokeOffset(scale.toFloat()) * scale
            assertEquals((scale / 2).coerceAtLeast(1).toFloat(), pixels)
        }
    }

    @Test
    fun keepsIconsAndPrivateGlyphsInTheirPack() {
        for (code in listOf(0xE001, 0xF0000, 0x2764, 0x2726, 0x2694, 0x2605, 0x2192, 0x200B)) {
            assertFalse(GameGlyphs.text(code))
        }
    }

    @Test
    fun replacesLettersNumbersPunctuationAndCombiningMarks() {
        for (letter in "ÜäçЖΩ字אش123!?+%€\u0301") assertTrue(GameGlyphs.text(letter.code))
    }

    @Test
    fun distinguishesModTextFromSpecialSheets() {
        assertTrue(ModFont.textName("ui/regular"))
        assertFalse(ModFont.textName("menu/icons"))
        assertFalse(ModFont.textName("emoji"))
        assertFalse(ModFont.textName("symbols/bold"))
        assertFalse(ModFont.textCoverage(0xE000..0xE100))
        assertFalse(ModFont.textCoverage(listOf(32, 65, 66)))
        assertTrue(ModFont.textCoverage(48..57))
        assertTrue(ModFont.textCoverage(0x4E00..0x4E20))
    }
}
