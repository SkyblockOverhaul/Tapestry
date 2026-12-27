package net.sbo.tapestry.api.hud

/**
 * The place of an element on the screen. It is immutable.
 *
 * @property anchor The point of the screen the offsets count from.
 * @property offsetX The distance from the anchor to the left edge of the element in GUI pixels, negative to the left.
 * @property offsetY The distance from the anchor to the upper edge of the element in GUI pixels, negative upwards.
 * @property scale The size chosen by the user, 0.5 to 5.
 * @property opacity 0 to 1. It is stored, but nothing draws with it yet.
 * @property overrides Own placements per context, keyed by the name of the [HudContext]. Game is this object itself and never a key.
 * @property width The unscaled size the element had when it was placed, or 0 in older saves. An element that changes its size later keeps
 *   the edge that lies closer to the side of the screen. The same goes for [height].
 */
data class HudLayout(
    val anchor: Anchor = Anchor.TOP_LEFT,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val opacity: Float = 1f,
    val hidden: Boolean = false,
    val locked: Boolean = false,
    val overrides: Map<String, HudLayout> = emptyMap(),
    val width: Float = 0f,
    val height: Float = 0f
) {
    fun inContext(context: HudContext): HudLayout = overrides[context.name] ?: this

    /** Stores the placement of one context and keeps all others. The [overrides] of [layout] are ignored. */
    fun replace(context: HudContext, layout: HudLayout): HudLayout =
        if (context == HudContext.GAME) layout.copy(overrides = overrides)
        else copy(overrides = overrides + (context.name to layout.copy(overrides = emptyMap())))

    fun x(width: Int) = anchor.horizontal * width + offsetX

    fun y(height: Int) = anchor.vertical * height + offsetY

    /**
     * A copy at another place with the closest anchor.
     *
     * @param x The new left edge in GUI pixels.
     * @param y The new upper edge in GUI pixels.
     * @param width The width of the screen in GUI pixels.
     * @param height The height of the screen in GUI pixels.
     */
    fun moved(x: Float, y: Float, scale: Float, width: Int, height: Int): HudLayout {
        val target = Anchor.nearest(x, y, width, height)
        return copy(anchor = target, offsetX = x - target.horizontal * width, offsetY = y - target.vertical * height, scale = scale)
    }
}
