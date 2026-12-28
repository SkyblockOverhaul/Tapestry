package net.sbo.tapestry.editor.move

import kotlin.math.abs
import kotlin.math.roundToInt
import net.sbo.tapestry.editor.canvas.PixelLines
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SnapPixelTest {
    @Test
    fun centerLinesCoverTheSamePixelsOnBothSides() {
        for (size in 600..2561) for (unit in 1..6) {
            val middle = size / 2f
            val thickness = PixelLines.thickness(middle, unit)
            val start = PixelLines.start(middle, thickness, size)
            assertEquals(size, start + start + thickness, "size $size unit $unit")
            assertTrue(abs(thickness - unit) <= 1)
        }
    }

    @Test
    fun linesStayOnTheScreen() {
        assertEquals(0, PixelLines.start(0f, 2, 1280))
        assertEquals(1278, PixelLines.start(1280f, 2, 1280))
    }

    @Test
    fun centeredElementsAreAtMostHalfAPixelOff() {
        val h = SnapAxis()
        val v = SnapAxis()
        for (window in intArrayOf(1280, 1281, 1366, 1920, 2560)) for (unit in 1..4) for (size in floatArrayOf(12f, 15f, 81f, 182f, 83.37f)) {
            val middle = window / (2f * unit)
            h.begin((window + unit - 1) / unit, 0, 1f / unit, middle)
            v.begin(300, 0, 1f / unit)
            val raw = middle - size / 2f + 1f / unit
            val x = h.resolve(raw, size, 20f, 10f, v, true, false, false)
            assertTrue(h.centered)
            val drawn = (x * unit).roundToInt() / unit.toFloat()
            assertTrue(h.aligned(drawn, size))
            assertTrue(abs((drawn + size / 2f) * unit - window / 2f) <= 0.51f, "window $window unit $unit size $size")
        }
    }

    @Test
    fun theGridCountsFromTheCenterLine() {
        val h = SnapAxis()
        val v = SnapAxis()
        h.begin(640, 0, 0.5f, 320f)
        v.begin(360, 0, 0.5f, 180f)
        assertEquals(330f, h.resolve(331.5f, 41f, 50f, 9f, v, false, true, false))
        assertEquals(300f, h.resolve(298f, 41f, 50f, 9f, v, false, true, false))
    }
}
