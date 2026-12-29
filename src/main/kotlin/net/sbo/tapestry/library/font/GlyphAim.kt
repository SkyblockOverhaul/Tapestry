package net.sbo.tapestry.library.font

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import org.joml.Matrix3x2fc

/** Where the text that Minecraft prepares right now lands on the screen. Without a GUI text it is text in the world. */
internal class GlyphAim {
    var slot = WORLD
        private set

    /** False while the letters of a near size stand in for this one. */
    var exact = true
        private set
    private var snap = false
    private var scale = 1f
    private var left = 0f
    private var top = 0f

    fun gui(pose: Matrix3x2fc, guiScale: Int, scales: GlyphScales) {
        scale = hypot(pose.m10(), pose.m11()) * guiScale
        slot = scales.slot(scale)
        exact = scales.exact(slot, scale)
        snap = scale > 0f && abs(pose.m00() * guiScale - scale) < SAME && abs(pose.m11() * guiScale - scale) < SAME && abs(pose.m01()) < SAME
        left = pose.m20() * guiScale
        top = pose.m21() * guiScale
    }

    fun world() {
        slot = WORLD
        snap = false
    }

    /** GUI glyphs have no smoothing. Between two screen pixels one of their columns would show twice. */
    fun x(x: Float) = if (snap) ((x * scale + left).roundToInt() - left) / scale else x

    /** The rows of a glyph count from the baseline, so that one has to meet a screen pixel. */
    fun y(y: Float) = if (snap) (((y + BASELINE) * scale + top).roundToInt() - top) / scale - BASELINE else y

    companion object {
        const val WORLD = GlyphScales.MAX
        const val BASELINE = 7f
        private const val SAME = 0.001f
    }
}
