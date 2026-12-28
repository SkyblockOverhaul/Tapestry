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
 * @property layer Elements with a higher number lie above the others, -9 to 9. Only the one of Game counts.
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
    val height: Float = 0f,
    val layer: Int = 0
) {
    /** The form from before [layer]. Mods built against it still call it. The same goes for the hidden [copy]. */
    @Deprecated("Only for mods built before layers", level = DeprecationLevel.HIDDEN)
    constructor(
        anchor: Anchor = Anchor.TOP_LEFT,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        scale: Float = 1f,
        opacity: Float = 1f,
        hidden: Boolean = false,
        locked: Boolean = false,
        overrides: Map<String, HudLayout> = emptyMap(),
        width: Float = 0f,
        height: Float = 0f
    ) : this(anchor, offsetX, offsetY, scale, opacity, hidden, locked, overrides, width, height, 0)

    @Deprecated("Only for mods built before layers", level = DeprecationLevel.HIDDEN)
    fun copy(
        anchor: Anchor = this.anchor,
        offsetX: Float = this.offsetX,
        offsetY: Float = this.offsetY,
        scale: Float = this.scale,
        opacity: Float = this.opacity,
        hidden: Boolean = this.hidden,
        locked: Boolean = this.locked,
        overrides: Map<String, HudLayout> = this.overrides,
        width: Float = this.width,
        height: Float = this.height
    ) = HudLayout(anchor, offsetX, offsetY, scale, opacity, hidden, locked, overrides, width, height, layer)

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
    fun moved(x: Float, y: Float, scale: Float, width: Int, height: Int): HudLayout =
        moved(Anchor.nearest(x, y, width, height), x, y, scale, width, height)

    internal fun moved(target: Anchor, x: Float, y: Float, scale: Float, width: Int, height: Int) =
        copy(anchor = target, offsetX = x - target.horizontal * width, offsetY = y - target.vertical * height, scale = scale)
}
