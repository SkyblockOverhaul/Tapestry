package net.sbo.tapestry.skyblock.scoreboard

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** Adds up how much a value changed in the last seconds, like `(+1,783)` or `(-2)`. */
internal class GainTracker(private val now: () -> Long) {
    private val numbers = NumberFormat.getNumberInstance(Locale.US).apply { maximumFractionDigits = 1 }
    private val gains = HashMap<Section, Gain>()

    private class Gain(var last: Double, var precision: Double) {
        var sum = 0.0
        var until = 0L
    }

    /**
     * Takes the current value and returns the change to show, or an empty text.
     *
     * @param precision One unit of the last digit. A smaller difference only means that another place rounds the same value.
     */
    fun follow(section: Section, value: Double, precision: Double = 0.0): String {
        val gain = gains.getOrPut(section) { Gain(value, precision) }
        if (now() >= gain.until) gain.sum = 0.0
        val change = value - gain.last
        if (change != 0.0 && abs(change) >= maxOf(gain.precision, precision)) {
            gain.sum += change
            gain.until = now() + SHOW_MS
        }
        gain.last = value
        gain.precision = precision
        if (gain.sum == 0.0) return ""
        return " (" + (if (gain.sum > 0) "+" else "") + numbers.format(gain.sum) + ")"
    }

    /** True once a shown change is over, so the board has to build again. */
    fun ended(): Boolean {
        val over = gains.values.filter { it.sum != 0.0 && now() >= it.until }
        over.forEach { it.sum = 0.0 }
        return over.isNotEmpty()
    }

    fun reset() = gains.clear()

    private companion object {
        const val SHOW_MS = 5000L
    }
}
