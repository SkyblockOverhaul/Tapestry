package net.sbo.tapestry.skyblock.statbars.stat

import java.text.NumberFormat
import java.util.Locale

/** Adds Overflow Mana to the Mana reading for the merged bar. The last result is kept, so equal values build no new text. */
internal class ManaMerge(private val peaks: SessionPeaks) {
    private val numbers = NumberFormat.getNumberInstance(Locale.US)
    private var cachedMana: Reading? = null
    private var cachedOverflow = 0f
    private var cachedScale = 0f
    private var combined: Reading? = null

    /** The scale uses the highest Overflow Mana of this session, so spending overflow never lowers the maximum. [mana] needs a maximum. */
    fun combine(mana: Reading, overflow: Float): Reading {
        val scale = maxOf(peaks.peak(Stat.OVERFLOW.name), overflow)
        if (scale <= 0f) return mana
        if (cachedMana == mana && cachedOverflow == overflow && cachedScale == scale) return checkNotNull(combined)
        val current = mana.current + overflow
        val maximum = checkNotNull(mana.maximum) + scale
        val text = numbers.format(current.toDouble()) + "/" + numbers.format(maximum.toDouble())
        cachedMana = mana
        cachedOverflow = overflow
        cachedScale = scale
        return Reading(text, current, maximum, overflow, mana.estimated).also { combined = it }
    }

    fun clear() {
        cachedMana = null
        combined = null
    }
}
