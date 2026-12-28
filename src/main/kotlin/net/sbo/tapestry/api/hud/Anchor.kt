package net.sbo.tapestry.api.hud

import kotlin.math.abs

/**
 * The point of the screen a position counts from. An element at the right edge keeps its distance to that edge when the window changes its
 * size.
 *
 * @property horizontal The place on the width of the screen, 0 left, 0.5 middle, 1 right.
 * @property vertical The place on the height of the screen, 0 top, 0.5 middle, 1 bottom.
 */
enum class Anchor(val horizontal: Float, val vertical: Float) {
    TOP_LEFT(0f, 0f), TOP(0.5f, 0f), TOP_RIGHT(1f, 0f),
    LEFT(0f, 0.5f), CENTER(0.5f, 0.5f), RIGHT(1f, 0.5f),
    BOTTOM_LEFT(0f, 1f), BOTTOM(0.5f, 1f), BOTTOM_RIGHT(1f, 1f);

    companion object {
        private fun nearest(value: Float, size: Int) = when {
            value < size * 0.25f -> 0
            value < size * 0.75f -> 1
            else -> 2
        }

        fun nearest(x: Float, y: Float, width: Int, height: Int): Anchor =
            entries[nearest(y, height) * 3 + nearest(x, width)]

        private fun side(start: Float, size: Float, screen: Int): Int {
            val end = screen - start - size
            return when {
                abs(start - end) <= screen * 0.04f || minOf(start, end) >= screen * 0.25f -> 1
                start < end -> 0
                else -> 2
            }
        }

        /** Like [nearest] for an element with a known size. It counts how much room is free on both sides, so a wide one keeps to its edge. */
        internal fun around(x: Float, y: Float, drawnWidth: Float, drawnHeight: Float, width: Int, height: Int): Anchor =
            entries[side(y, drawnHeight, height) * 3 + side(x, drawnWidth, width)]
    }
}
