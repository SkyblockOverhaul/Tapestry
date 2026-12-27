package net.sbo.tapestry.style

import kotlin.math.max
import kotlin.math.min
import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.api.style.StyleProp

/**
 * A color that runs through all hues. It is stored like a normal color with `~` in place of `#`. The stored color sets the tone: its
 * strength, brightness and opacity stay, so a pastel color gives a pastel rainbow. Gray and black have no hue, they get a clear one.
 * Colors move in steps of [STEP_MS], so an element builds its content at most that often, and only while it uses one.
 */
object Rainbow {
    private const val MARK = '~'
    private const val STEP_MS = 50L
    private const val PERIOD_MS = 4000L
    private const val HUES = 6f

    /** Weaker colors than this take [CLEAR] instead, else white would stay white. */
    private const val MIN_STRENGTH = 0.2f
    private const val CLEAR = 0.7f
    private const val MIN_LIGHT = 0.35f
    private const val TEXT_SPREAD = 0.6f
    private const val STOPS = 6
    private const val PIECES = 12

    fun isRainbow(color: String?) = color != null && color.startsWith(MARK)

    /** Turns the rainbow of a stored color on or off. An invisible color becomes visible when it is turned on. */
    fun of(color: String, on: Boolean): String = when {
        !on -> plain(color)
        color.length == 9 && color.endsWith("00") -> MARK + color.substring(1, 7) + "ff"
        else -> MARK + color.substring(1)
    }

    fun plain(color: String) = if (isRainbow(color)) "#" + color.substring(1) else color

    fun step() = System.nanoTime() / 1_000_000L / STEP_MS

    fun moves(style: ElementStyle?) = style != null && style.values.any { part -> part.values.any { isRainbow(it) && StyleProp.validColor(it) } }

    /** The color of this moment. [argb] sets the tone and the opacity. An [offset] of 1 is once around the rainbow. */
    fun now(argb: Int, offset: Float = 0f): Int {
        val r = (argb shr 16 and 255) / 255f
        val g = (argb shr 8 and 255) / 255f
        val b = (argb and 255) / 255f
        val high = max(r, max(g, b))
        val low = min(r, min(g, b))
        val strength = if (high <= 0f) 0f else (high - low) / high
        val s = if (strength < MIN_STRENGTH) CLEAR else strength
        val v = if (high < MIN_LIGHT) 1f else high
        val time = step() * STEP_MS % PERIOD_MS / PERIOD_MS.toFloat()
        val hue = (time + offset).mod(1f)
        fun channel(shift: Float): Int {
            val k = (shift + hue * HUES).mod(HUES)
            return ((v - v * s * max(0f, min(k, min(4f - k, 1f)))) * 255f).toInt().coerceIn(0, 255)
        }
        return argb and -0x1000000 or (channel(5f) shl 16) or (channel(3f) shl 8) or channel(1f)
    }

    /**
     * Cuts a text into at most [PIECES] pieces with their CSS colors, so the rainbow runs through it. A broken color gives one piece that
     * inherits its color.
     */
    internal fun pieces(text: String, color: String): List<Pair<String, String>> {
        val argb = StyleProp.argb(plain(color)) ?: return listOf(text to "inherit")
        val size = (text.length + PIECES - 1) / PIECES
        val result = ArrayList<Pair<String, String>>(PIECES)
        var from = 0
        while (from < text.length) {
            var end = min(from + size, text.length)
            if (end < text.length && text[end].isLowSurrogate()) end++
            result += text.substring(from, end) to css(now(argb, -TEXT_SPREAD * from / text.length))
            from = end
        }
        return result
    }

    /** A CSS gradient with the whole rainbow at this moment, running to the right. */
    internal fun gradient(color: String): String {
        val argb = StyleProp.argb(plain(color)) ?: return "transparent"
        return (0..STOPS).joinToString(", ", "linear-gradient(90deg, ", ")") { css(now(argb, -it / STOPS.toFloat())) }
    }

    private fun css(argb: Int) = checkNotNull(StyleProp.rgba(StyleProp.color(argb)))
}
