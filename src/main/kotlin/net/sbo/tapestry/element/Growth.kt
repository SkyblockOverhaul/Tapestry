package net.sbo.tapestry.element

import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout

/**
 * Which edge of an element stays in place when its content gets larger or smaller. All positions and sizes are in GUI pixels.
 * The user can choose the edge. Without a choice, so for null or `auto`, the place on the screen decides.
 * A size of 0 means the element was not measured yet, then nothing moves.
 */
internal object Growth {
    private const val MIDDLE_FROM = 0.48f
    private const val MIDDLE_TO = 0.52f
    private const val LOWER = 2f / 3f

    /**
     * The left edge for a new width. In the left half of the screen the left edge stays, in the right half the right one. Around the
     * middle the element grows to both sides.
     *
     * @param left The left edge the position was made for.
     * @param placed The width the position was made for.
     * @param now The current width.
     * @param screen The width of the screen.
     * @param side `left`, `center` or `right` to keep that side.
     */
    fun left(left: Float, placed: Float, now: Float, screen: Int, side: String? = null): Float {
        if (placed <= 0f || now <= 0f || screen <= 0) return left
        kept(left, placed - now, side)?.let { return it }
        val middle = (left + placed / 2f) / screen
        return when {
            middle < MIDDLE_FROM -> left
            middle > MIDDLE_TO -> left + placed - now
            else -> left + (placed - now) / 2f
        }
    }

    fun toLeft(left: Float, placed: Float, screen: Int, side: String? = null) = when (side) {
        "right" -> true
        "left", "center" -> false
        else -> placed > 0f && screen > 0 && (left + placed / 2f) / screen > MIDDLE_TO
    }

    /**
     * The top edge for a new height. Lists grow downwards, only in the lower third of the screen they grow upwards. The parameters are
     * like those of [left], with `top`, `center` or `bottom` for [side].
     */
    fun top(top: Float, placed: Float, now: Float, screen: Int, side: String? = null): Float {
        if (placed <= 0f || now <= 0f || screen <= 0) return top
        kept(top, placed - now, side)?.let { return it }
        return if ((top + placed / 2f) / screen > LOWER) top + placed - now else top
    }

    /**
     * The same places on the screen for another choice of sides, for Game and every own place. They then belong to the current size.
     *
     * @param width The current width without the scale.
     * @param sideX The side that counted until now.
     */
    fun rebase(base: HudLayout, width: Float, height: Float, screenWidth: Int, screenHeight: Int, sideX: String?, sideY: String?): HudLayout {
        fun convert(place: HudLayout): HudLayout {
            val scale = place.scale
            val drawnWidth = width * scale
            val drawnHeight = height * scale
            val x = left(place.x(screenWidth), (if (place.width > 0f) place.width else width) * scale, drawnWidth, screenWidth, sideX)
                .coerceIn(0f, (screenWidth - drawnWidth).coerceAtLeast(0f))
            val y = top(place.y(screenHeight), (if (place.height > 0f) place.height else height) * scale, drawnHeight, screenHeight, sideY)
                .coerceIn(0f, (screenHeight - drawnHeight).coerceAtLeast(0f))
            val anchor = Anchor.around(x, y, drawnWidth, drawnHeight, screenWidth, screenHeight)
            return place.moved(anchor, x, y, scale, screenWidth, screenHeight).copy(width = width, height = height)
        }
        return convert(base).copy(overrides = base.overrides.mapValues { convert(it.value) })
    }

    /** The edge at [start] after the size got smaller by [less], or null when the user chose nothing. */
    private fun kept(start: Float, less: Float, side: String?) = when (side) {
        "left", "top" -> start
        "center" -> start + less / 2f
        "right", "bottom" -> start + less
        else -> null
    }
}
