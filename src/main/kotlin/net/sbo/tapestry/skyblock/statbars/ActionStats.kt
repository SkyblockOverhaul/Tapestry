package net.sbo.tapestry.skyblock.statbars

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.util.StringDecomposer

/**
 * [symbol] is the SkyBlock glyph Hypixel uses for the stat. It is the alt text of the icon.
 * [icon] is a vector icon in the stat color. It can replace the name and stays sharp at every size.
 */
internal enum class Stat(val title: String, val color: String, val symbol: String) {
    HEALTH("Health", "#ff6868", "❤"),
    DEFENSE("Defense", "#68db75", "❈"),
    MANA("Mana", "#55dfff", "✎"),
    OVERFLOW("Overflow Mana", "#38aaa9", "ʬ"),
    VITALITY("Vitality", "#ff9595", "♨");

    val icon = "tapestry:icons/stat/" + name.lowercase() + ".svg"

    /** The icon with a dark outline baked into the SVG. It is rasterized at screen resolution, so the edge stays smooth. */
    val outlined = "tapestry:icons/stat/" + name.lowercase() + "-outline.svg"
}

internal data class Reading(
    val text: String,
    val current: Float,
    val maximum: Float?,
    val overflow: Float = 0f,
    val estimated: Boolean = false
)

/** Only real messages contribute. World changes and editor previews do not start a new SkyBlock session. */
internal class SessionPeaks {
    private val peaks = mutableMapOf<String, Float>()

    /** Defense from the last message that showed it. Survives island changes until the session ends. */
    var defense: Reading? = null

    fun reading(key: String, text: String, current: Float, maximum: Float?): Reading {
        val peak = peaks[key] ?: 0f
        if (current > peak) peaks[key] = current
        if (maximum != null && maximum > 0f) return Reading(text, current, maximum)
        return Reading(text, current, maxOf(peak, current), estimated = true)
    }

    fun peak(key: String) = peaks[key] ?: 0f

    fun reset() {
        peaks.clear()
        defense = null
    }
}

/**
 * Parse the styled message at delivery. Retain the original styles of everything outside recognized spans.
 * Only the five stats and the known [Extra] parts leave the action bar. Everything else stays vanilla.
 * Once Health, Defense, Mana, Overflow Mana or Vitality appear in this SkyBlock session they stay visible
 * across temporary notices such as Bits gains or NOT ENOUGH MANA until the session ends.
 */
internal class ActionStats(private val peaks: SessionPeaks, private val extras: ExtraFields = ExtraFields(null)) {
    val readings = arrayOfNulls<Reading>(Stat.entries.size)
    private val found = arrayOfNulls<Reading>(Stat.entries.size)
    private val plain = StringBuilder()
    private val run = StringBuilder()
    private val tokenMatcher = token.matcher("")
    private var removed = BooleanArray(0)

    fun reset() {
        readings.fill(null)
    }

    fun parse(message: Component): Component? {
        plain.setLength(0)
        StringDecomposer.iterateFormatted(message, Style.EMPTY) { _, _, code ->
            plain.appendCodePoint(code)
            true
        }
        if (removed.size < plain.length) removed = BooleanArray(plain.length)
        else removed.fill(false, 0, plain.length)
        found.fill(null)
        var anyStat = false
        val matcher = tokenMatcher.reset(plain)
        while (matcher.find()) {
            val symbolPos = matcher.start(3)
            if (symbolPos < 0) continue
            val stat = when (plain[symbolPos]) {
                '', '❤', '♥' -> Stat.HEALTH
                '', '❈' -> Stat.DEFENSE
                '', '✎' -> Stat.MANA
                '', 'ʬ' -> Stat.OVERFLOW
                '', '♨' -> Stat.VITALITY
                else -> continue
            }
            if (found[stat.ordinal] != null) continue
            val valueStart = matcher.start(1)
            val valueEnd = matcher.end(1)
            if (valueStart < 0) continue
            val maxStart = matcher.start(2)
            val maxEnd = matcher.end(2)
            val text = plain.substring(valueStart, if (maxEnd >= 0) maxEnd else valueEnd)
            val current = number(plain, valueStart, valueEnd)
            val maximum = if (maxStart >= 0) number(plain, maxStart, maxEnd) else null
            found[stat.ordinal] = peaks.reading(stat.name, text, current, maximum)
            removed.fill(true, matcher.start(), matcher.end())
            anyStat = true
        }
        val defense = Stat.DEFENSE.ordinal
        if (found[defense] != null) peaks.defense = found[defense]
        else if (found[Stat.HEALTH.ordinal] != null && readings[defense] == null) found[defense] = peaks.defense
        if (anyStat) {
            for (i in found.indices) {
                val next = found[i]
                if (next != null) readings[i] = next
            }
        }
        extras.begin()
        var known = false
        for (kind in Extra.entries) if (extra(kind)) known = true
        if (!anyStat && !known) return message
        return if (extras.observing) message else remainder(message)
    }

    private fun extra(kind: Extra): Boolean {
        if (plain.indexOf(kind.marker) < 0) return false
        val match = kind.pattern.matcher(plain)
        while (match.find()) {
            var free = true
            for (i in match.start() until match.end()) if (removed[i]) free = false
            if (!free) continue
            extras.accept(kind, match.group())
            removed.fill(true, match.start(), match.end())
            return true
        }
        return false
    }

    private fun remainder(message: Component): Component? {
        val first = plain.indices.firstOrNull { !removed[it] && !plain[it].isWhitespace() } ?: return null
        val last = plain.indices.last { !removed[it] && !plain[it].isWhitespace() }
        val result = Component.empty()
        var style = Style.EMPTY
        var offset = 0
        run.setLength(0)
        fun flush() {
            if (run.isNotEmpty()) result.append(Component.literal(run.toString()).withStyle(style))
            run.setLength(0)
        }
        StringDecomposer.iterateFormatted(message, Style.EMPTY) { _, current, code ->
            if (offset in first..last && !removed[offset]) {
                if (style != current) flush()
                style = current
                run.appendCodePoint(code)
            }
            offset += Character.charCount(code)
            true
        }
        flush()
        return result
    }

    private companion object {
        const val NUMBER = """(\d{1,12}(?:,\d{3}){0,3}(?:\.\d{1,6})?)"""
        val token = Regex(
            """(?<![\d,./+-])$NUMBER(?:/$NUMBER)?\h*([\uE010\u2764\u2665\uE008\u2748\uE003\u270E\uE017\u02AC\uE028\u2668])""" +
                """(?:\h*(?:Overflow Mana|Mana|Defense|Health|Vitality)\b)?"""
        ).toPattern()

        fun number(source: CharSequence, start: Int, end: Int): Float {
            var whole = 0.0
            var fraction = 0.0
            var divisor = 1.0
            var decimal = false
            for (i in start until end) {
                val c = source[i]
                if (c == ',') continue
                if (c == '.') {
                    decimal = true
                    continue
                }
                val digit = c - '0'
                if (decimal) {
                    fraction = fraction * 10.0 + digit
                    divisor *= 10.0
                } else {
                    whole = whole * 10.0 + digit
                }
            }
            return (whole + fraction / divisor).toFloat()
        }
    }
}
