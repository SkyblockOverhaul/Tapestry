package net.sbo.tapestry.skyblock.statbars.view

import kotlin.math.roundToInt
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.statbars.stat.Reading
import net.sbo.tapestry.skyblock.statbars.stat.Stat
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.style.Rainbow
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div

/** The bar of a stat: its width, its fill and the colors of both. Everything here runs only while [statView] builds a document. */
internal object StatTrack {
    private const val SCALE = 1000
    private const val FRAME_WIDTH = 90
    private const val FRAME_PADDING = 8
    private const val BAR_RADIUS = 2
    private const val BAR_HEIGHT = 5

    fun frameWidth(look: ElementLook) = look.length(Looks.FRAME, StyleProp.WIDTH) ?: FRAME_WIDTH

    /** The padding and the outline of both sides together. */
    fun inset(look: ElementLook): Int {
        val padding = look.length(Looks.FRAME, StyleProp.PADDING)?.times(2) ?: FRAME_PADDING
        return padding + (look.length(Looks.FRAME, StyleProp.BORDER_WIDTH) ?: 0) * 2
    }

    /**
     * Sets [ElementLook.track] and returns the frame width, both in GUI pixels. [beside] is the room of the icon left of the bar.
     * A bar without an own width fills the frame. One with its own width keeps it and the frame grows when it needs more room.
     */
    fun measure(look: ElementLook, bar: Boolean, beside: Int): Int {
        val frame = frameWidth(look)
        if (!bar) return frame
        val room = inset(look) + beside
        look.track = look.length(Looks.BAR, StyleProp.WIDTH) ?: (frame - room).coerceAtLeast(StyleProp.WIDTH.min)
        return maxOf(frame, look.track + room)
    }

    /**
     * Adds the bar. Call [measure] first because it sets the width.
     * A background under the whole fill would show as a dark fringe along the rounded edge, so the empty part starts at the fill end.
     * It reaches one radius under the rounded fill, so the curve has the empty color behind it.
     * With merged mana the mana box takes the rest of the fill, so no gap shows between overflow and mana.
     */
    fun NodeBuilder.track(stat: Stat?, reading: Reading, tint: String, look: ElementLook) {
        val maximum = reading.maximum ?: 0f
        val linked = look.value(Looks.BAR, StyleProp.WIDTH) == null
        val base = look.css(Looks.BAR) + if (StyleProp.ring(look.source[Looks.BAR]) > 0) "" else "background-color: transparent;"
        val style = if (linked) base + "width: " + look.track + "px;" else base
        val empty = StyleProp.rgba(look.color(Looks.BAR, StyleProp.BACKGROUND) ?: Looks.TRACK_COLOR) ?: "rgba(63, 65, 71, 1)"
        val fillImage = StyleProp.image(look.source[Looks.BAR], StyleProp.FILL_IMAGE)
        val emptyImage = StyleProp.image(look.source[Looks.BAR], StyleProp.TRACK_IMAGE)?.let {
            " background-image: " + StyleProp.url(it) + "; background-size: " + look.track + "px 100%; background-position: 100% 0; background-repeat: no-repeat;"
        }.orEmpty()
        div(className = "stat-track", style = style) {
            val minimum = if (reading.overflow > 0f) 1 else 0
            val fill = if (maximum > 0f) (reading.current / maximum * SCALE).roundToInt().coerceIn(minimum, SCALE) else 0
            if (absorbed(stat, reading)) {
                val base = (maximum / reading.current * SCALE).roundToInt().coerceIn(1, SCALE - 1)
                div(className = "stat-part", style = "width: " + percent(base) + "; background: " + fillColor(stat, tint, look) + ";" + reveal(fillImage, look, 0))
                div(className = "stat-rest", style = "background: " + absorption(look) + ";")
                return@div
            }
            val partial = fill in 1 until SCALE
            val radius = minOf(look.length(Looks.BAR, StyleProp.RADIUS) ?: BAR_RADIUS, (look.length(Looks.BAR, StyleProp.HEIGHT) ?: BAR_HEIGHT) / 2)
            if (fill < SCALE) {
                val rest = look.track * (SCALE - fill) / SCALE.toFloat() + if (partial) radius else 0
                div(className = "stat-empty", style = "width: " + tenths(minOf(rest, look.track.toFloat())) + "px; background: $empty;" + emptyImage)
            }
            if (fill > 0) {
                val color = fillColor(stat, tint, look)
                val boundary = if (reading.overflow > 0f) (reading.overflow / maximum * SCALE).roundToInt().coerceIn(1, fill) else 0
                val end = if (partial && radius > 0) " border-top-right-radius: ${radius}px; border-bottom-right-radius: ${radius}px;" else ""
                if (boundary > 0) {
                    val overflow = StyleProp.rgba(look.color(Looks.BAR, StyleProp.OVERFLOW_FILL) ?: Looks.OVERFLOW_COLOR) ?: color
                    div(className = "stat-part", style = "width: " + percent(boundary) + "; background: $overflow;" + (if (boundary == fill) end else "") + reveal(fillImage, look, 0))
                }
                if (boundary < fill) {
                    div(className = "stat-part", style = "width: " + percent(fill - boundary) + "; background: $color;" + end + reveal(fillImage, look, boundary))
                }
            }
        }
    }

    /** True for health above a maximum the server sent, which comes from absorption. The bar then spans maximum plus absorption. */
    fun absorbed(stat: Stat?, reading: Reading): Boolean {
        val maximum = reading.maximum ?: return false
        return stat == Stat.HEALTH && !reading.estimated && maximum > 0f && reading.current > maximum
    }

    fun absorption(look: ElementLook) =
        StyleProp.rgba(look.color(Looks.BAR, StyleProp.ABSORB_FILL) ?: Looks.ABSORB_COLOR) ?: "rgba(255, 201, 77, 1)"

    /** The fill image spans the whole bar and each part shows its own piece of it. [from] is where the part starts in fill steps. */
    private fun reveal(image: String?, look: ElementLook, from: Int): String {
        if (image == null) return ""
        val offset = if (from == 0) "0" else "-" + tenths(look.track * from / SCALE.toFloat()) + "px"
        return " background-image: " + StyleProp.url(image) + "; background-size: " + look.track + "px 100%; background-position: " + offset +
            " 0; background-repeat: no-repeat;"
    }

    /** The style of a simple bar with one fill. The outline would color the empty part too, so that one gets its color back. */
    fun plain(look: ElementLook, empty: String): String {
        val css = look.css(Looks.BAR)
        if (StyleProp.ring(look.source[Looks.BAR]) == 0) return css
        return css + " background-color: " + StyleProp.rgba(look.color(Looks.BAR, StyleProp.BACKGROUND) ?: empty) + ";"
    }

    fun fillColor(stat: Stat?, tint: String, look: ElementLook): String {
        val base = look.color(Looks.BAR, StyleProp.FILL) ?: stat?.color ?: tint
        if (Rainbow.isRainbow(base)) return Rainbow.gradient(base)
        val start = StyleProp.rgba(base) ?: tint
        val end = if (look.value(Looks.BAR, StyleProp.FILL_MODE) == "gradient") fadeEnd(look, base) else null
        return if (end == null) start else "linear-gradient(90deg, $start, $end)"
    }

    private fun fadeEnd(look: ElementLook, base: String): String? {
        look.color(Looks.BAR, StyleProp.FILL_END)?.let { return StyleProp.rgba(it) }
        val argb = StyleProp.argb(base) ?: return null
        return StyleProp.rgba(StyleProp.color(Looks.shade(argb)))
    }

    private fun tenths(value: Float): String {
        val steps = (value * 10f).roundToInt()
        return (steps / 10).toString() + "." + steps % 10
    }

    private fun percent(steps: Int) = (steps / 10).toString() + "." + steps % 10 + "%"
}
