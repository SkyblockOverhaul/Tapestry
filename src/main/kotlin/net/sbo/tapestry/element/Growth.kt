package net.sbo.tapestry.element

/**
 * Which edge of an element stays in place when its content gets larger or smaller. All positions and sizes are in GUI pixels.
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
     */
    fun left(left: Float, placed: Float, now: Float, screen: Int): Float {
        if (placed <= 0f || now <= 0f || screen <= 0) return left
        val middle = (left + placed / 2f) / screen
        return when {
            middle < MIDDLE_FROM -> left
            middle > MIDDLE_TO -> left + placed - now
            else -> left + (placed - now) / 2f
        }
    }

    fun toLeft(left: Float, placed: Float, screen: Int) = placed > 0f && screen > 0 && (left + placed / 2f) / screen > MIDDLE_TO

    /**
     * The top edge for a new height. Lists grow downwards, only in the lower third of the screen they grow upwards. The parameters are
     * like those of [left].
     */
    fun top(top: Float, placed: Float, now: Float, screen: Int): Float {
        if (placed <= 0f || now <= 0f || screen <= 0) return top
        return if ((top + placed / 2f) / screen > LOWER) top + placed - now else top
    }
}
