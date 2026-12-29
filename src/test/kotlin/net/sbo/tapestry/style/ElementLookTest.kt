package net.sbo.tapestry.style

import net.sbo.tapestry.api.style.StyleCss
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.effect.FrameFit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ElementLookTest {
    @Test
    fun movingCornersNeedNoNewDocument() {
        val look = ElementLook()
        look.update(mapOf("frame" to mapOf(StyleProp.BORDER_TOP_LEFT.key to "~ff0000ff")))
        assertFalse(look.moving || look.advance())
        look.update(mapOf("frame" to mapOf(StyleProp.BACKGROUND.key to "~ff0000ff")))
        assertTrue(look.moving)
    }

    @Test
    fun effectsFitTheFrame() {
        assertEquals(8f, FrameFit.radius(16, 90f, 16f))
        assertEquals(5f, FrameFit.radius(5, 90f, 16f))
        assertEquals(23f, FrameFit.side(23.33f))
    }

    @Test
    fun anImageLiesInsideOfTheOutline() {
        assertEquals(3, StyleCss.layerRadius(mapOf(StyleProp.RADIUS.key to "5", StyleProp.BORDER_WIDTH.key to "2")))
        assertEquals(0, StyleCss.layerRadius(mapOf(StyleProp.BORDER_WIDTH.key to "9")))
    }
}
