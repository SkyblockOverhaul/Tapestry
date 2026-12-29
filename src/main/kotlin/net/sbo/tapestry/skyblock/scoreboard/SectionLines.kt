package net.sbo.tapestry.skyblock.scoreboard

import java.time.Instant
import java.util.Locale
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.pet.read.PetTexts
import net.sbo.tapestry.skyblock.scoreboard.source.SkyBlockTime

/** Applies the options of a section that need more than one line or a value from another section. Blank lines stay where they are. */
internal object SectionLines {
    const val BETWEEN = " | "
    private val percent = Regex("""\(([\d.]+)%\)""")
    private val level = Regex("""\[Lvl (\d+)] (.+)""")
    private val clock = Regex("""\d{1,2}:\d{2}[ap]m""", RegexOption.IGNORE_CASE)
    private val minutes = Regex("""(\d{1,2}):\d{2}([ap]m)""", RegexOption.IGNORE_CASE)
    private val dayMinutes = Regex("""\b(\d{2}):\d{2}\b""")
    private val flight = Regex("""\d+(?::\d+)+""")

    fun apply(rows: MutableMap<Section, MutableList<String>>, style: BoardStyle) {
        fun change(section: Section, edit: (String) -> String) = rows[section]?.replaceAll { if (it.isEmpty()) it else edit(it) }
        if (!style.on(Section.LOBBY, StyleProp.LOBBY_DATE, true)) change(Section.LOBBY) { it.substringAfter(' ') }
        if (style.on(Section.TIME, StyleProp.SMOOTH_TIME, false)) SkyBlockTime.clock(Instant.now().toEpochMilli()).let { now -> change(Section.TIME) { clock.replace(it, now) } }
        if (!style.on(Section.TIME, StyleProp.TIME_MINUTES, true)) {
            val day = style.on(Section.TIME, StyleProp.CLOCK_24, false)
            change(Section.TIME) { if (day) dayMinutes.replace(LineFormat.clock(it), "$1") else minutes.replace(it, "$1$2") }
        }
        change(Section.BANK) { bank(it, style.text(Section.BANK, StyleProp.BANK_LAYOUT, "coop")) }
        if (style.on(Section.GEMS, StyleProp.GEMS_AREA, false) && rows[Section.AREA]?.any { "Community Center" in it } != true) rows.remove(Section.GEMS)
        if (style.on(Section.PET, StyleProp.PET_DETAIL, false)) rows[Section.PET]?.let { rows[Section.PET] = it.flatMapTo(ArrayList(), ::pet) }
    }

    /** Runs before [stats] so they show it too. Hypixel leaves the available bits out when there are none. */
    fun bitsTotal(rows: MutableMap<Section, MutableList<String>>, style: BoardStyle) {
        if (!style.on(Section.BITS, StyleProp.BITS_TOTAL, false)) return
        val open = rows.remove(Section.BITS_AVAILABLE)?.firstOrNull { it.isNotEmpty() }?.substringAfter(':')?.trim() ?: "0"
        rows[Section.BITS]?.replaceAll { if (it.isEmpty()) it else "$it/$open" }
    }

    /** The server sends the shared account first. */
    private fun bank(line: String, layout: String): String {
        val parts = line.substringAfter(':').split('/').map { it.trim() }
        if (parts.size != 2 || layout == "coop") return line
        if (layout == "personal") return "Bank: ${parts[1]} / ${parts[0]}"
        val sum = parts.map { PetTexts.number(it) ?: return line }.sum()
        return "Bank: " + "%,d".format(Locale.US, sum.toLong())
    }

    private fun pet(line: String): List<String> {
        val match = level.find(line) ?: return listOf(line)
        val share = percent.find(line)?.let { " (${it.groupValues[1]}%)" }.orEmpty()
        return listOf(line.substring(0, match.range.first) + percent.replace(match.groupValues[2], "").trim(), " Lvl. " + match.groupValues[1] + share)
    }

    /** True for a value of nothing, like `Motes: 0` or an expired effect. */
    fun empty(section: Section, line: String): Boolean {
        if (!section.hasLabel || ':' !in line) return false
        return LineFormat.nothing(LineFormat.withoutGain(line.substringAfter(':')).trim())
    }

    /** All event lines in the order the user wants. Without one they sort by what comes next or stay like the server sent them. */
    fun events(events: Map<EventKind, List<String>>, style: BoardStyle, order: List<String>, hidden: Set<String>): MutableList<String> {
        val result = ArrayList<String>()
        for (kind in kinds(events, style, order)) {
            if (kind.name in hidden) continue
            val lines = events[kind]?.mapNotNull { line -> if (keeps(kind, line, style)) shown(kind, line, style) else null }.orEmpty()
            if (lines.isEmpty()) continue
            if (result.isNotEmpty() && style.on(Section.EVENT, StyleProp.EVENT_GAPS, false)) result += ""
            val together = kind == EventKind.MINING && style.on(Section.EVENT, StyleProp.TOGETHER, false)
            for (line in lines) {
                if (together && line.startsWith("Nearby Players:")) result += "Better Together"
                result += line
            }
            if (!style.on(Section.EVENT, StyleProp.ALL_EVENTS, true)) break
        }
        return result
    }

    private fun kinds(events: Map<EventKind, List<String>>, style: BoardStyle, order: List<String>): List<EventKind> {
        if (order.isNotEmpty()) return EventKind.ordered(order)
        val present = events.keys.toList()
        if (!style.on(Section.EVENT, StyleProp.SORT_EVENTS, true)) return present
        return present.sortedBy { kind -> events[kind]?.firstOrNull()?.let(LineFormat::eventPriority) ?: Int.MAX_VALUE }
    }

    private val powders = listOf("Mithril", "Gemstone", "Glacite", "Whispers", "Forest Whispers")

    private fun keeps(kind: EventKind, line: String, style: BoardStyle) = kind != EventKind.MINING && kind != EventKind.FORAGING ||
        style.on(Section.EVENT, StyleProp.EVENT_POWDER, true) || line.dropWhile { !it.isLetter() }.let { text -> powders.none(text::startsWith) }

    private fun shown(kind: EventKind, line: String, style: BoardStyle) =
        if (kind != EventKind.FLIGHT_DURATION || !style.on(Section.EVENT, StyleProp.FLIGHT_LETTERS, false)) line else flight.replace(line) { match ->
            val parts = match.value.split(':').map { it.toLong() }
            SkyBlockTime.span(parts.fold(0L) { sum, part -> sum * 60 + part } * 1000L)
        }

    private fun value(rows: Map<Section, List<String>>, section: Section) =
        rows[section]?.firstOrNull { ':' in it }?.substringAfter(':')?.trim()?.ifEmpty { null }

    /** The sections [stats] has a value for. */
    fun shownStats(rows: Map<Section, List<String>>, chosen: List<Section>) = chosen.filter { value(rows, it) != null }

    /** Several values without their labels in one line, like `1,234 | 500`. */
    fun stats(rows: Map<Section, List<String>>, chosen: List<Section>, perLine: Int): MutableList<String> = chosen.mapNotNull { value(rows, it) }.chunked(perLine.coerceAtLeast(1)).mapTo(ArrayList()) { it.joinToString(BETWEEN) }
}
