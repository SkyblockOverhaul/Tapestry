package net.sbo.tapestry.api.style

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TextOutlineTest {
    private fun css(vararg values: Pair<StyleProp, String>) = StyleProp.css(values.associate { (prop, value) -> prop.key to value })

    private fun lastShadow(css: String) = css.substringAfterLast("text-shadow: ").substringBefore(';')

    @Test
    fun keepsTheOldShadowValues() {
        assertEquals("1px 1px 0 rgba(0, 0, 0, 0.75)", lastShadow(css(StyleProp.SHADOW to "true")))
        assertEquals("none", lastShadow(css(StyleProp.SHADOW to "false")))
    }

    @Test
    fun drawsTheOutlineAroundTheText() {
        val outline = lastShadow(css(StyleProp.SHADOW to "outline", StyleProp.TEXT_EDGE to "#ff0000ff"))
        assertEquals(8, outline.split("rgba(255, 0, 0, 1.0)").size - 1)
        assertTrue("0.125em" in lastShadow(css(StyleProp.SHADOW to "outline", StyleProp.FONT to "minecraft")))
    }
}
