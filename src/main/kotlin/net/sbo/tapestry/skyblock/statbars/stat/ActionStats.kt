package net.sbo.tapestry.skyblock.statbars.stat

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.util.StringDecomposer
import net.sbo.tapestry.skyblock.statbars.ExtraFields

/**
 * Takes the five stats and the known [Extra] parts out of an action bar message. Everything else keeps its style and stays vanilla.
 * A stat that appeared once stays visible until the session ends, because notices like NOT ENOUGH MANA hide it for a moment.
 *
 * @param cuts False returns every message as it is and only reads it.
 */
internal class ActionStats(
    private val peaks: SessionPeaks,
    private val extras: ExtraFields = ExtraFields(null),
    private val cuts: Boolean = !extras.observing
) {
    val readings = arrayOfNulls<Reading>(Stat.entries.size)
    private val found = arrayOfNulls<Reading>(Stat.entries.size)
    private val plain = StringBuilder()
    private val run = StringBuilder()
    private val tokenMatcher = token.matcher("")
    private var removed = BooleanArray(0)

    /** Whether the last message had anything to read. */
    var hit = false
        private set

    fun reset() {
        readings.fill(null)
    }

    /** Returns what is left for the vanilla action bar, or null for nothing. */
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
        hit = anyStat || known
        return if (hit && cuts) remainder(message) else message
    }

    /** Looks for one kind of part outside the spans that are already recognized. */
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

    /** The characters nobody recognized, with their styles. Null when only spaces are left. */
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

        /** Group 1 is the value, group 2 the optional maximum and group 3 the glyph of the stat. */
        val token = Regex(
            """(?<![\d,./+-])$NUMBER(?:/$NUMBER)?\h*([\uE010\u2764\u2665\uE008\u2748\uE003\u270E\uE017\u02AC\uE028\u2668])""" +
                """(?:\h*(?:Overflow Mana|Mana|Defense|Health|Vitality)\b)?"""
        ).toPattern()

        /** Reads a number with separators and decimals without making a text of it. */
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
