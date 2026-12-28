package net.sbo.tapestry.skyblock.statbars.stat

/** The highest value of every stat in this SkyBlock session. It is the maximum for stats that come without one. */
internal class SessionPeaks {
    private val peaks = mutableMapOf<String, Float>()
    var defense: Reading? = null

    /** Without a maximum from the server the peak takes its place and the reading counts as estimated. */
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
