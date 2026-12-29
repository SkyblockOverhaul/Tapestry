package net.sbo.tapestry.element.effect

import com.mojang.blaze3d.vertex.VertexConsumer
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.renderer.state.gui.GuiElementRenderState
import org.joml.Matrix3x2f

/** The whole GUI pixels a rectangle under [pose] touches on the screen. */
internal fun touchedPixels(pose: Matrix3x2f, x: Float, y: Float, width: Float, height: Float): ScreenRectangle {
    val left = floor(x).toInt()
    val top = floor(y).toInt()
    return ScreenRectangle(left, top, ceil(x + width).toInt() - left, ceil(y + height).toInt() - top).transformMaxBounds(pose)
}

/** One quad over a whole frame for the rounded shaders of WeaveUI. The place is in GUI pixels under [pose]. */
internal abstract class FrameQuad(
    protected val pose: Matrix3x2f,
    protected val x: Float,
    protected val y: Float,
    protected val width: Float,
    protected val height: Float,
    radius: Float
) : GuiElementRenderState {
    private val bounds = touchedPixels(pose, x, y, width, height)

    /** Two corners in one number, each as half GUI pixels. */
    private val corners = (radius * 2f).roundToInt().coerceIn(0, MAX_CORNER).let { it or (it shl 8) }

    /** The corners in the order the pipeline wants: top left, bottom left, bottom right, top right. */
    override fun buildVertices(consumer: VertexConsumer) {
        vertex(consumer, 0, x, y)
        vertex(consumer, 1, x, y + height)
        vertex(consumer, 2, x + width, y + height)
        vertex(consumer, 3, x + width, y)
    }

    protected abstract fun vertex(consumer: VertexConsumer, corner: Int, px: Float, py: Float)

    protected fun VertexConsumer.radii(): VertexConsumer = setUv2(corners, corners)

    override fun scissorArea(): ScreenRectangle? = null

    override fun bounds(): ScreenRectangle? = bounds

    protected companion object {
        const val MAX_CORNER = 255

        fun eighths(value: Float) = (value * 8f).roundToInt()
    }
}
