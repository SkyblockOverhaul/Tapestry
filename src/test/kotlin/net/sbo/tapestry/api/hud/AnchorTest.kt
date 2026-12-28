package net.sbo.tapestry.api.hud

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AnchorTest {
    private fun around(x: Float, y: Float, width: Float, height: Float) = Anchor.around(x, y, width, height, 640, 360)

    private fun placed(x: Float, y: Float, width: Float, height: Float) =
        HudLayout().moved(around(x, y, width, height), x, y, 1f, 640, 360)

    @Test
    fun keepsAWideElementAtItsEdge() {
        assertEquals(960f - 300f, placed(340f, 10f, 300f, 20f).x(960), 0.01f)
        assertEquals(540f - 150f, placed(10f, 210f, 40f, 150f).y(540), 0.01f)
        assertEquals(10f, placed(10f, 10f, 400f, 200f).x(960), 0.01f)
    }

    @Test
    fun keepsTheMiddle() {
        assertEquals(Anchor.CENTER, around(20f, 10f, 600f, 340f))
        assertEquals(Anchor.CENTER, around(300f, 170f, 40f, 20f))
        assertEquals(Anchor.CENTER, around(170f, 170f, 40f, 20f))
        assertEquals(Anchor.BOTTOM, around(229f, 338f, 182f, 22f))
    }

    @Test
    fun takesTheNearerEdge() {
        assertEquals(Anchor.TOP_LEFT, around(4f, 4f, 40f, 20f))
        assertEquals(Anchor.TOP_RIGHT, around(500f, 4f, 100f, 20f))
        assertEquals(Anchor.BOTTOM_LEFT, around(4f, 300f, 40f, 40f))
        assertEquals(Anchor.RIGHT, around(400f, 160f, 300f, 40f))
    }

    @Test
    fun keepsTheOldRuleForHosts() {
        assertEquals(Anchor.TOP, HudLayout().moved(340f, 10f, 1f, 640, 360).anchor)
    }
}
