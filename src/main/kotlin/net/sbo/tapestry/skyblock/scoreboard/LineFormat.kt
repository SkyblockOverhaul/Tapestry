package net.sbo.tapestry.skyblock.scoreboard

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DateTimeException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import net.sbo.tapestry.skyblock.text.ColorCodes

/**
 * Reads and changes single scoreboard lines. A change replaces only the matching part, so icons and labels around it stay intact.
 * Runs only for lines that changed. Lines have no formatting codes unless a function says otherwise.
 */
internal object LineFormat {
    private val clock = Regex("""\b(1[0-2]|0?[1-9]):([0-5]\d)\s*([ap])m\b""", RegexOption.IGNORE_CASE)
    private val date = Regex("""\b(0?[1-9]|1[0-2])/(0?[1-9]|[12]\d|3[01])/(\d{4}|\d{2})\b""")
    private val number = Regex("""(?<![\w.,])(?:\d{1,3}(?:,\d{3})+|\d{4,})(?:\.\d+)?(?![\w.,])""")

    /** Hypixel cuts long lines, so the end of a change can be missing at the end of the line. */
    private val gain = Regex("""\h*\((?:[+-][\d,.]+[kKmMbB]?\)|[+-]?[\d,.]*[kKmMbB]?$)""")
    private val zero = Regex("""0(?:\.0+)?(?:/0)?""")
    private const val CENTURY = 2000
    private val units = listOf("", "k", "M", "B", "T")
    private val level = Regex("""\[(?:Lvl|Level)\s+\d+]\s*""", RegexOption.IGNORE_CASE)
    private val dungeon = Regex("""The Catacombs\s*\([FM]\d+\)|Dungeon Cleared:|Cleared:\s*\d+%""", RegexOption.IGNORE_CASE)

    private val slayerArea = Regex(
        """Hub|Graveyard|Coal Mine|Wilderness|Ruins|Crypt|Spider|Arachne|Howling|Park|The End|Dragon|Void Sepulture|Crimson|Burning|Stronghold|Smoldering|Rift|Stillgore|Chateau""",
        RegexOption.IGNORE_CASE
    )

    private val eventLine = Regex(
        """^(?:Event|Next Event|Jacob'?s Contest|Spooky Festival|Traveling Zoo|New Year|Jerry'?s Workshop|Season of Jerry|Dark Auction|Hoppity|Carnival|Mining Fiesta|Fishing Festival|Mythological|Cult of the Fallen Star|Election|Mayor|Broodmother|Magma Boss|Kuudra|Dragon)""",
        RegexOption.IGNORE_CASE
    )

    fun inDungeon(line: String) = dungeon.containsMatchIn(line)

    /** Returns [raw] itself when it has no codes, so the common case does not allocate. */
    fun stripFormatting(raw: String): String {
        val first = raw.indexOf('\u00a7')
        if (first < 0) return raw
        val out = StringBuilder(raw.length)
        out.append(raw, 0, first)
        var i = first
        while (i < raw.length) {
            if (raw[i] == '\u00a7' && i + 1 < raw.length) i += 2
            else out.append(raw[i++])
        }
        return out.toString()
    }

    fun inSlayerArea(line: String) = slayerArea.containsMatchIn(line)

    fun isEvent(line: String) = eventLine.containsMatchIn(line)

    /** For sorting events. Lower ones come first, so the next event is last. */
    fun eventPriority(line: String): Int {
        val lower = line.lowercase()
        return when {
            lower.startsWith("next event") -> 40
            "jacob" in lower || "spooky" in lower || "mythological" in lower || "dark auction" in lower -> 0
            "fiesta" in lower || "fishing festival" in lower || "carnival" in lower -> 5
            "dragon" in lower || "magma boss" in lower || "kuudra" in lower || "broodmother" in lower -> 10
            "jerry" in lower || "new year" in lower || "hoppity" in lower || "traveling zoo" in lower -> 15
            "election" in lower || "mayor" in lower || "cult" in lower -> 20
            else -> 30
        }
    }

    /** True for a value that says there is none, like `0`, `0/0` or `Expired`. */
    fun nothing(value: String) = value.isEmpty() || value == "Expired" || zero.matches(value)

    fun withoutLevel(line: String) = level.replaceFirst(line, "")

    fun withoutGain(line: String) = gain.replace(line, "")

    fun hasGain(line: String) = gain.containsMatchIn(line)

    fun perk(line: String) = line.startsWith("- ") || line.startsWith("\u2022 ") || line.startsWith("\u2726 ")

    /** Replaces the label in front of the colon. A line without a colon, the party leader and a [perk] stay as they are. Color codes end with the label. */
    fun label(line: String, prefix: String): String {
        if (prefix.isEmpty() || ':' !in line || line.startsWith("Party Leader:", true) || perk(line)) return line
        val end = if (ColorCodes.SIGN in prefix) ":${ColorCodes.SIGN}r" else ":"
        return prefix.removeSuffix(":") + end + line.substringAfter(':')
    }

    /** @param plain True for the exact orange of Minecraft. */
    fun season(line: String, plain: Boolean = false) = when {
        plain && "Autumn" in line -> "color: #ffaa00;"
        "Spring" in line -> "color: #88db8e;"
        "Summer" in line -> "color: #ffda61;"
        "Autumn" in line -> "color: #ffa65a;"
        "Winter" in line -> "color: #92dcff;"
        else -> ""
    }

    fun clock(line: String) = clock.replace(line) {
        val hour = it.groupValues[1].toInt() % 12 + if (it.groupValues[3].equals("p", true)) 12 else 0
        hour.toString().padStart(2, '0') + ":" + it.groupValues[2]
    }

    private val dates = mapOf(
        "us" to "MM/dd/yyyy", "us-dash" to "MM-dd-yyyy", "uk" to "dd/MM/yyyy", "uk-dash" to "dd-MM-yyyy", "iso" to "yyyy-MM-dd", "ymd" to "yyyy/MM/dd",
        "long" to "dd MMMM yyyy", "short" to "dd MMM yyyy", "us-long" to "MMMM dd, yyyy", "us-short" to "MMM dd, yyyy"
    ).mapValues { DateTimeFormatter.ofPattern(it.value, Locale.ENGLISH) }

    private fun written(date: MatchResult, format: DateTimeFormatter): String {
        val (month, day, year) = date.destructured
        return try {
            LocalDate.of(year.toInt() + if (year.length == 2) CENTURY else 0, month.toInt(), day.toInt()).format(format)
        } catch (_: DateTimeException) {
            date.value
        }
    }

    /** Rewrites American dates. [order] is one of the choices of the date, anything unknown keeps the line. */
    fun date(line: String, order: String?): String {
        dates[order]?.let { format -> return date.replace(line) { written(it, format) } }
        if (order != "day" && order != "year") return line
        return date.replace(line) {
            val month = it.groupValues[1].padStart(2, '0')
            val day = it.groupValues[2].padStart(2, '0')
            val year = it.groupValues[3]
            if (order == "year") "$year-$month-$day" else "$day/$month/$year"
        }
    }

    /** Shortens numbers from 1,000 on to one decimal, like `1.3M` for `1,250,000`. */
    fun compact(line: String) = number.replace(line) {
        val value = it.value.replace(",", "").toBigDecimalOrNull() ?: return@replace it.value
        var unit = ((value.precision() - value.scale() - 1) / 3).coerceIn(0, units.lastIndex)
        if (unit == 0) return@replace it.value
        fun scaled() = value.movePointLeft(unit * 3).setScale(1, RoundingMode.HALF_UP)
        if (unit < units.lastIndex && scaled() >= BigDecimal(1000)) unit++
        scaled().stripTrailingZeros().toPlainString() + units[unit]
    }
}
