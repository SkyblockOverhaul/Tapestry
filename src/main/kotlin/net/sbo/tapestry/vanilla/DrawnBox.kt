package net.sbo.tapestry.vanilla

import kotlin.math.abs
import net.minecraft.client.gui.navigation.ScreenRectangle
import org.joml.Matrix3x2fc

/** The box around everything a vanilla layer draws in one frame of the editor, in GUI pixels. */
internal class DrawnBox {
    var left = Float.MAX_VALUE
        private set
    var top = Float.MAX_VALUE
        private set
    var right = -Float.MAX_VALUE
        private set
    var bottom = -Float.MAX_VALUE
        private set
    private var exactLeft = 0f
    private var exactTop = 0f
    private var exactRight = 0f
    private var exactBottom = 0f
    val filled get() = right > left && bottom > top

    fun reset() {
        left = Float.MAX_VALUE
        top = Float.MAX_VALUE
        right = -Float.MAX_VALUE
        bottom = -Float.MAX_VALUE
    }

    /**
     * Keeps the edges of a rectangle before Minecraft rounds the position down and the size up. Rounded edges would show an element on half a
     * pixel next to where it is drawn. Call it right before [include].
     */
    fun exact(rect: ScreenRectangle, pose: Matrix3x2fc) {
        val ax = pose.m00() * rect.left()
        val bx = pose.m00() * rect.right()
        val cx = pose.m10() * rect.top()
        val dx = pose.m10() * rect.bottom()
        val ay = pose.m01() * rect.left()
        val by = pose.m01() * rect.right()
        val cy = pose.m11() * rect.top()
        val dy = pose.m11() * rect.bottom()
        exactLeft = pose.m20() + minOf(ax, bx) + minOf(cx, dx)
        exactRight = pose.m20() + maxOf(ax, bx) + maxOf(cx, dx)
        exactTop = pose.m21() + minOf(ay, by) + minOf(cy, dy)
        exactBottom = pose.m21() + maxOf(ay, by) + maxOf(cy, dy)
    }

    fun include(rect: ScreenRectangle) {
        left = minOf(left, edge(rect.left(), exactLeft))
        top = minOf(top, edge(rect.top(), exactTop))
        right = maxOf(right, edge(rect.right(), exactRight))
        bottom = maxOf(bottom, edge(rect.bottom(), exactBottom))
    }

    private fun edge(rounded: Int, exact: Float) = if (abs(exact - rounded) <= 1f) exact else rounded.toFloat()
}
