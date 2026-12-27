package net.sbo.tapestry.style

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.menu.limited
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RainbowTest {
    private val smile = String(Character.toChars(0x1F600))

    @Test
    fun switchesOnAndOff() {
        assertEquals("~ff5555cc", Rainbow.of("#ff5555cc", true))
        assertEquals("#ff5555cc", Rainbow.of("~ff5555cc", false))
        assertEquals("~0e0e10ff", Rainbow.of("#0e0e1000", true))
        assertEquals("#ff5555cc", Rainbow.plain("~ff5555cc"))
        assertTrue(StyleProp.validColor("~ff5555cc"))
        assertFalse(StyleProp.validColor("~ff5555"))
    }

    @Test
    fun keepsOpacityAndRunsThroughAllHues() {
        val colors = (0 until 6).map { Rainbow.now(0x80ff0000.toInt(), it / 6f) }
        assertTrue(colors.all { it ushr 24 == 0x80 })
        assertEquals(6, colors.distinct().size)
        assertNotEquals(0xffffff, Rainbow.now(-1) and 0xffffff)
        assertNotEquals(0, Rainbow.now(0xff000000.toInt()) and 0xffffff)
    }

    @Test
    fun cutsTextIntoFewPiecesWithoutBreakingEmoji() {
        val text = smile.repeat(20) + "abc"
        val pieces = Rainbow.pieces(text, "~ff5555ff")
        assertEquals(text, pieces.joinToString("") { it.first })
        assertTrue(pieces.size <= 13 && pieces.none { it.first.first().isLowSurrogate() })
        assertTrue(StyleProp.COLOR.css("~ff5555ff").startsWith("color: rgba("))
        assertTrue(Rainbow.pieces("", "~ff5555ff").isEmpty())
    }

    @Test
    fun limitsNeverSplitAnEmoji() {
        assertEquals("ab", "ab$smile".limited(3))
        assertEquals("ab$smile", "ab$smile".limited(4))
        assertEquals("", "".limited(3))
    }
}
