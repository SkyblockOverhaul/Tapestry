package net.sbo.tapestry.editor.canvas

import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.editor.EditorTarget

/**
 * Editor lines and boxes on real screen pixels. A GUI pixel is too coarse for them: the middle of the screen and a centered
 * element often sit on half a GUI pixel, and rounding there shows them next to each other instead of on each other.
 */
internal object PixelLines {
    private val unit get() = Minecraft.getInstance().window.guiScale.coerceAtLeast(1)

    /**
     * The width of a line in screen pixels, close to one GUI pixel. The line covers the same number of pixels on both sides of its middle
     * [at], so the width is even around a pixel border and odd around the middle of a pixel.
     */
    fun thickness(at: Float, unit: Int): Int {
        val odd = (at * 2f).roundToInt() and 1
        return if (unit and 1 == odd) unit else if (unit > 1) unit - 1 else 2
    }

    fun start(at: Float, thickness: Int, size: Int) = ((at * 2f).roundToInt() - thickness shr 1).coerceIn(0, maxOf(0, size - thickness))

    fun line(ctx: GuiGraphicsExtractor, at: Float, upright: Boolean, color: Int) {
        val window = Minecraft.getInstance().window
        val unit = unit
        val size = thickness(at * unit, unit)
        val start = start(at * unit, size, if (upright) window.width else window.height)
        begin(ctx, unit)
        if (upright) ctx.fill(start, 0, start + size, window.height, color) else ctx.fill(0, start, window.width, start + size, color)
        ctx.pose().popMatrix()
    }

    /** Draws the box of an element with an inner border of one GUI pixel. A color of 0 draws nothing. */
    fun box(ctx: GuiGraphicsExtractor, target: EditorTarget, fill: Int, stroke: Int) =
        box(ctx, target.renderX, target.renderY, target.renderX + target.drawnWidth, target.renderY + target.drawnHeight, fill, stroke)

    fun box(ctx: GuiGraphicsExtractor, x0: Float, y0: Float, x1: Float, y1: Float, fill: Int, stroke: Int) {
        val unit = unit
        val x = (x0 * unit).roundToInt()
        val y = (y0 * unit).roundToInt()
        val right = (x1 * unit).roundToInt()
        val bottom = (y1 * unit).roundToInt()
        begin(ctx, unit)
        if (fill != 0) ctx.fill(x, y, right, bottom, fill)
        if (stroke != 0) {
            ctx.fill(x, y, right, y + unit, stroke)
            ctx.fill(x, bottom - unit, right, bottom, stroke)
            ctx.fill(x, y + unit, x + unit, bottom - unit, stroke)
            ctx.fill(right - unit, y + unit, right, bottom - unit, stroke)
        }
        ctx.pose().popMatrix()
    }

    private fun begin(ctx: GuiGraphicsExtractor, unit: Int) {
        ctx.pose().pushMatrix()
        ctx.pose().scale(1f / unit, 1f / unit)
    }
}
