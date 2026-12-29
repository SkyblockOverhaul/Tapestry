package net.sbo.tapestry.skyblock.scoreboard.source

/** The clock of SkyBlock, which runs from a fixed moment and never stops. A day lasts 20 minutes and a year has 12 months of 31 days. */
internal object SkyBlockTime {
    private const val START = 1_559_829_300_000L
    private const val HOUR = 50_000L
    const val DAY = 24 * HOUR
    private const val MONTH = 31 * DAY
    private const val YEAR = 12 * MONTH

    /** A new mayor comes on the 27th day of Late Spring. */
    private const val ELECTION = 2 * MONTH + 26 * DAY

    /** The time as `7:32pm`. */
    fun clock(now: Long): String {
        val time = (now - START) % DAY
        val hour = (time / HOUR).toInt()
        val minute = (time % HOUR * 60 / HOUR).toInt()
        return "${if (hour % 12 == 0) 12 else hour % 12}:${minute.toString().padStart(2, '0')}${if (hour < 12) "am" else "pm"}"
    }

    /** The real milliseconds until the next mayor. */
    fun untilMayor(now: Long): Long {
        val left = ELECTION - (now - START) % YEAR
        return if (left > 0) left else left + YEAR
    }

    /** The moment the mayor came into office. */
    fun mayorSince(now: Long) = now + untilMayor(now) - YEAR

    private val unit = Regex("""(\d+)\s*(years?|y|months?|mo|M|weeks?|w|days?|d|hours?|h|minutes?|min|m|seconds?|s)(?![A-Za-z])""")
    private const val MINUTE_MS = 60_000L
    private const val HOUR_MS = 60 * MINUTE_MS
    private const val DAY_MS = 24 * HOUR_MS

    /** Rewrites a time like `4 months, 16 days` or `35h` as [span] writes it. Any other text stays. */
    fun shorter(text: String): String {
        val sum = unit.findAll(text).sumOf { it.groupValues[1].toLong() * millis(it.groupValues[2]) }
        return if (sum > 0) span(sum) else text.trim()
    }

    /** Hypixel counts a month as 30 days here. */
    private fun millis(unit: String) = when {
        unit.startsWith('y') -> 365 * DAY_MS
        unit == "M" || unit.startsWith("mo") -> 30 * DAY_MS
        unit.startsWith('w') -> 7 * DAY_MS
        unit.startsWith('d') -> DAY_MS
        unit.startsWith('h') -> HOUR_MS
        unit.startsWith('m') -> MINUTE_MS
        else -> 1000L
    }

    /** The two largest units, like `3d 8h` or `12m`. */
    fun span(millis: Long): String {
        val minutes = millis / 60_000L
        val days = minutes / 1440
        val hours = minutes / 60 % 24
        return when {
            days > 0 -> if (hours > 0) "${days}d ${hours}h" else "${days}d"
            hours > 0 -> if (minutes % 60 > 0) "${hours}h ${minutes % 60}m" else "${hours}h"
            minutes > 0 -> "${minutes}m"
            else -> "${millis / 1000L}s"
        }
    }
}
