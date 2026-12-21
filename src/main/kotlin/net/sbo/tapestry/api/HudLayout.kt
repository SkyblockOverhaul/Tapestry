package net.sbo.tapestry.api

/** Screen anchors refer to the unpushed top left of an element. */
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
    }
}

/** Immutable placement. Resolve on activation and resize only. Context keys select full replacement layouts. */
data class HudLayout(
    val anchor: Anchor = Anchor.TOP_LEFT,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val opacity: Float = 1f,
    val hidden: Boolean = false,
    val locked: Boolean = false,
    val overrides: Map<String, HudLayout> = emptyMap()
) {
    fun inContext(context: HudContext): HudLayout = overrides[context.name] ?: this

    fun replace(context: HudContext, layout: HudLayout): HudLayout =
        if (context == HudContext.GAME) layout.copy(overrides = overrides)
        else copy(overrides = overrides + (context.name to layout.copy(overrides = emptyMap())))

    fun x(width: Int) = anchor.horizontal * width + offsetX
    fun y(height: Int) = anchor.vertical * height + offsetY

    fun moved(x: Float, y: Float, scale: Float, width: Int, height: Int): HudLayout {
        val target = Anchor.nearest(x, y, width, height)
        return copy(anchor = target, offsetX = x - target.horizontal * width, offsetY = y - target.vertical * height, scale = scale)
    }
}
