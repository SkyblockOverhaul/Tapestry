package net.sbo.tapestry.element.effect

import kotlin.math.roundToInt

/** Sizes of a frame the way WeaveUI draws them, so an effect ends exactly at the frame. */
internal object FrameFit {
    fun side(length: Float) = length.roundToInt().toFloat()

    /** Corners never take more than half of the smaller side. */
    fun radius(radius: Int, width: Float, height: Float) = minOf(radius.toFloat(), width / 2f, height / 2f).coerceAtLeast(0f)
}
