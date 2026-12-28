package net.sbo.tapestry.editor.menu.style

import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.style.Looks
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StyleCopyTest {
    private val health = mapOf(
        "frame" to mapOf("width" to "120", "radius" to "8", "background" to "#11223344"),
        "bar" to mapOf("fill" to "#ff0000ff", "fillMode" to "gradient", "height" to "9"),
        "value" to mapOf("color" to "#ff0000ff", "size" to "10")
    )

    @Test
    fun keepsTheOwnColorsUnlessAsked() {
        val own = mapOf("bar" to mapOf("fill" to "#0000ffff", "radius" to "5"), "frame" to mapOf("padding" to "7"))
        val kept = StyleCopy.merge(Looks.health, health, Looks.mana, own, false)
        assertEquals(health["frame"], kept["frame"])
        assertEquals(mapOf("fill" to "#0000ffff", "fillMode" to "gradient", "height" to "9"), kept["bar"])
        assertEquals(mapOf("size" to "10"), kept["value"])
        assertEquals("#ff0000ff", StyleCopy.merge(Looks.health, health, Looks.mana, own, true).getValue("bar")["fill"])
    }

    @Test
    fun otherKindsKeepTheirSizeAndTakeTheDefaultLook() {
        val clear = listOf(StylePart("frame", "Frame", linkedMapOf(StyleProp.WIDTH to "182", StyleProp.BACKGROUND to "#00000000", StyleProp.PREFIX to "")))
        val copy = StyleCopy.merge(Looks.stat, emptyMap(), clear, mapOf("frame" to mapOf("width" to "200", "prefix" to "Lv. ")), false)
        assertEquals("200", copy.getValue("frame")["width"])
        assertEquals("Lv. ", copy.getValue("frame")["prefix"])
        assertEquals(Looks.stat.first().defaults[StyleProp.BACKGROUND], copy.getValue("frame")["background"])
    }

    @Test
    fun needsASharedPart() {
        assertTrue(StyleCopy.possible(Looks.board, Looks.gear))
        assertTrue(StyleCopy.possible(Looks.extra, Looks.stat))
        assertFalse(StyleCopy.possible(net.sbo.tapestry.vanilla.Crosshair.parts, Looks.stat))
    }
}
