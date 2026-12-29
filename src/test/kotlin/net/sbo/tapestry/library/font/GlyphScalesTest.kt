package net.sbo.tapestry.library.font

import kotlin.math.abs
import kotlin.math.roundToInt
import org.joml.Matrix3x2f
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GlyphScalesTest {
    private fun GlyphScales.hold(scale: Float): Int {
        slot(scale)
        repeat(GlyphScales.STEADY_TICKS) { next() }
        return slot(scale)
    }

    @Test
    fun aSizeInUseGetsItsOwnLetters() {
        val scales = GlyphScales(2f)
        assertEquals(0, scales.slot(2f))
        assertEquals(0, scales.slot(3f))
        assertEquals(1, scales.hold(3f))
        assertEquals(3f, scales[1])
    }

    @Test
    fun anAnimationBorrowsTheNearestSize() {
        val scales = GlyphScales(2f)
        scales.hold(4f)
        for (step in 0..100) {
            scales.next()
            assertTrue(scales.slot(2.01f + step * 0.017f) < 2)
        }
    }

    @Test
    fun unusedSizesMakeRoomOnlyWhenAllPlacesAreTaken() {
        val freed = ArrayList<Int>()
        val scales = GlyphScales(1f, freed::add)
        for (i in 1 until GlyphScales.MAX) assertEquals(i, scales.hold(1f + i * 0.25f))
        assertTrue(scales.hold(12.8f) != 0 && scales[scales.hold(12.8f)] != 12.8f)
        assertTrue(freed.isEmpty())
        repeat(GlyphScales.UNUSED_TICKS) {
            scales.next()
            scales.slot(1.25f)
        }
        assertEquals(2, scales.hold(12.8f))
        assertEquals(scales[scales.slot(12.8f)], scales[2])
        assertEquals(listOf(2), freed)
        assertEquals(1, scales.slot(1.25f))
        assertEquals(0, scales.slot(1f))
        assertFalse(scales.stale)
    }

    @Test
    fun aTitleGetsItsSizeAlsoWhenAllPlacesAreTaken() {
        val scales = GlyphScales(2f)
        for (i in 1 until GlyphScales.MAX) scales.hold(2f + i * 0.0625f)
        repeat(GlyphScales.IDLE_TICKS) { scales.next() }
        assertEquals(8f, scales[scales.hold(8f)])
        assertEquals(0, scales.slot(2f))
    }

    @Test
    fun manyChangesAskForANewFont() {
        val freed = ArrayList<Int>()
        val scales = GlyphScales(1f, freed::add)
        for (i in 1 until GlyphScales.MAX) scales.hold(1f + i * 0.25f)
        var size = 8f
        while (freed.size < GlyphScales.MAX_CHANGES) {
            assertFalse(scales.stale)
            repeat(GlyphScales.UNUSED_TICKS + 1) { scales.next() }
            size += 1 / 64f
            scales.hold(size)
        }
        assertTrue(scales.stale)
        assertFalse(0 in freed)
    }

    @Test
    fun lettersAlwaysStartOnAScreenPixel() {
        val aim = GlyphAim()
        for (scale in listOf(0.7f, 1f, 1.5f, 2f)) for (gui in 1..4) {
            aim.gui(Matrix3x2f().translate(10.3f, 5.25f).scale(scale), gui, GlyphScales(gui.toFloat()))
            for (x in listOf(0f, 1.5f, 7.33f)) {
                val left = (aim.x(x) * scale + 10.3f) * gui
                val base = ((aim.y(x) + GlyphAim.BASELINE) * scale + 5.25f) * gui
                assertTrue(abs(left - left.roundToInt()) < 0.01f)
                assertTrue(abs(base - base.roundToInt()) < 0.01f)
            }
        }
    }

    @Test
    fun aBorrowedSizeIsNotExact() {
        val aim = GlyphAim()
        val scales = GlyphScales(2f)
        aim.gui(Matrix3x2f().scale(1.5f), 2, scales)
        assertFalse(aim.exact)
        repeat(GlyphScales.STEADY_TICKS) { scales.next() }
        aim.gui(Matrix3x2f().scale(1.5f), 2, scales)
        assertTrue(aim.exact)
        aim.gui(Matrix3x2f(), 2, scales)
        assertTrue(aim.exact)
    }

    @Test
    fun turnedTextAndTheWorldKeepTheirPlace() {
        val aim = GlyphAim()
        aim.gui(Matrix3x2f().rotate(0.5f), 2, GlyphScales(2f))
        assertEquals(1.3f, aim.x(1.3f))
        aim.world()
        assertEquals(1.3f, aim.y(1.3f))
        assertEquals(GlyphAim.WORLD, aim.slot)
    }

    @Test
    fun worldTextNeverShrinksAPictureBelowHalf() {
        for (pixels in listOf(1.01f, 1.5f, 2f, 2.5f, 3.9f, 4.1f, 8f)) {
            val scale = WorldGlyph.scale(WorldGlyph.level(pixels))
            assertTrue(scale >= pixels && scale <= pixels * 2)
        }
    }

    @Test
    fun aSpyglassAsksForALargerPicture() {
        val size = 0.025f / 12
        assertEquals(2, WorldGlyph.level(size * WorldGlyph.factor(1080, 70f)))
        assertEquals(0, WorldGlyph.level(size * WorldGlyph.factor(1080, 7f)))
    }
}
