package net.sbo.tapestry.data

import com.google.gson.Gson
import net.sbo.tapestry.api.hud.HudLayout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class LayoutCheckTest {
    @Test
    fun badNumbersNeverReachTheFile() {
        val good = HudLayout(offsetX = 5f, scale = 2f)
        assertSame(good, good.fitted())
        val bad = HudLayout(offsetX = Float.NaN, scale = 0.1f, opacity = 9f, overrides = mapOf("CHAT" to HudLayout(scale = 40f)))
        val fitted = bad.fitted()
        fitted.check()
        assertEquals(0.5f, fitted.scale)
        assertEquals(5f, fitted.overrides.getValue("CHAT").scale)
    }

    @Test
    fun layersStayInRangeAndAreOptional() {
        assertEquals(9, HudLayout(layer = 40).fitted().layer)
        assertEquals(-9, HudLayout(layer = -40).fitted().layer)
        val old = Gson().fromJson("""{"anchor": "TOP", "offsetX": 4.0}""", HudLayout::class.java)
        assertEquals(0, old.layer)
        assertSame(old, old.fitted())
    }
}
