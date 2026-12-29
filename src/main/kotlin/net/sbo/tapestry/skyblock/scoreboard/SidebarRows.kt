package net.sbo.tapestry.skyblock.scoreboard

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.text.ColorCodes
import net.sbo.tapestry.skyblock.text.LiveValues
import net.sbo.tapestry.skyblock.text.Placeholder
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks

/** Turns the collected lines of every section into the rows the scoreboard shows. The options come from the style of the sections. */
internal object SidebarRows {
    /** Stands for a blank line the user asked for until [gaps] knows its neighbors. */
    private const val GAP = "\n"
    private const val MAX_TEXT = 240
    private const val MAX_LABEL = 40

    /** The footer of the test server is `alpha.hypixel.net`. */
    private const val ALPHA = "alpha."

    private val customHeadTail = listOf(Section.TITLE, Section.FOOTER)
    private val customTexts = customHeadTail + Section.CUSTOM

    /** The lines of other games have no section, so the own order does not count there. */
    private val elsewhere = listOf(Section.TITLE, Section.OTHER, Section.CUSTOM, Section.FOOTER)
    private val compactable = setOf(Section.PURSE, Section.BANK, Section.GEMS, Section.BITS, Section.BITS_AVAILABLE, Section.POWDER,
        Section.MOTES, Section.BRASS, Section.SOWDUST, Section.KERNELS, Section.NORTH_STARS, Section.SOULFLOW, Section.STATS)

    /**
     * Changes [rows] on the way. While [editing], values in own texts show a sample when the game has none. An empty text is a separator.
     *
     * @param hidden The sections that are turned off. One that is on but has no line hands its blank line to the next one.
     * @param gains A change like ` (+20)` for the first line of a section.
     * @param outside True in lobbies and other games, where the title of the server can stay.
     */
    fun of(
        rows: MutableMap<Section, MutableList<String>>, look: ElementLook, order: List<Section>, hidden: Set<String>, gains: Map<Section, String>, editing: Boolean,
        outside: Boolean = false
    ): List<Pair<Section, String>> {
        addCustom(rows, look, hidden, editing, outside)
        applyRules(rows, look)
        val display = look.source[Looks.DISPLAY].orEmpty()
        val noZero = display[StyleProp.HIDE_ZERO.key] == "true"
        val globalCompact = display[StyleProp.COMPACT.key] == "true"
        var gap = false
        val ordered = (if (outside) elsewhere else order).flatMap { section ->
            if (section.name in hidden) return@flatMap emptyList()
            val values = look.source[section.part]
            var gain = gains[section].orEmpty()
            val lines = rows[section].orEmpty().mapNotNull { line ->
                if (noZero && SectionLines.empty(section, line)) return@mapNotNull null
                format(section, line, if (outside) values?.minus(StyleProp.MARK_UNKNOWN.key) else values, globalCompact)?.let { text -> section to if (text.isEmpty()) text else text + gain.also { gain = "" } }
            }
            if (values?.get(StyleProp.GAP_ABOVE.key) == "true") gap = true
            if (!gap || lines.none { it.second.isNotEmpty() }) return@flatMap lines
            gap = false
            listOf(section to GAP) + lines
        }
        val separators = display[StyleProp.SEPARATORS.key]
        val spaced = gaps(ordered)
        return if (separators == "one" || separators == "all") separated(spaced, separators, display[StyleProp.TRIM_EDGES.key] != "false") else spaced
    }

    /** An own gap only shows between two lines, never at an edge or beside a blank line. */
    private fun gaps(rows: List<Pair<Section, String>>): List<Pair<Section, String>> {
        if (rows.none { it.second == GAP }) return rows
        val result = ArrayList<Pair<Section, String>>()
        for ((i, row) in rows.withIndex()) {
            if (row.second != GAP) result.add(row)
            else if (result.lastOrNull()?.second?.isNotEmpty() == true && rows[i + 1].second.isNotEmpty()) result.add(row.first to "")
        }
        return result
    }

    fun isLive(look: ElementLook): Boolean =
        customTexts.any { section -> ownTexts.any { look.value(section.part, it)?.let(Placeholder::isLive) == true } }

    private val ownTexts = listOf(StyleProp.CUSTOM_TEXT, StyleProp.ALPHA_TEXT)

    /** Puts the own title and footer in place of the first server line and adds the custom lines. All of them are split at `|`. */
    private fun addCustom(rows: MutableMap<Section, MutableList<String>>, look: ElementLook, hidden: Set<String>, editing: Boolean, outside: Boolean) {
        fun text(section: Section, prop: StyleProp = StyleProp.CUSTOM_TEXT): List<String> {
            val stored = look.value(section.part, prop)?.take(MAX_TEXT)?.trim()
            if (section.name in hidden || stored.isNullOrEmpty()) return emptyList()
            return LiveValues.fill(stored, editing).split('|').map { it.trim() }.dropLastWhile { it.isEmpty() }
        }
        for (section in customHeadTail) {
            if (section == Section.TITLE && outside && look.value(section.part, StyleProp.TITLE_OUTSIDE) == "false") continue
            val alpha = section == Section.FOOTER && rows[section].orEmpty().any { ALPHA in it }
            val own = (if (alpha) text(section, StyleProp.ALPHA_TEXT) else emptyList()).ifEmpty { text(section) }.ifEmpty { continue }
            val lines = rows.getOrPut(section) { mutableListOf() }
            val start = lines.indexOfFirst { it.isNotEmpty() }
            if (start >= 0) lines.removeAt(start)
            lines.addAll(if (start < 0) lines.size else start, own)
        }
        text(Section.CUSTOM).filter { it.isNotEmpty() }.ifEmpty { null }?.let { rows[Section.CUSTOM] = it.toMutableList() }
    }

    private fun applyRules(rows: MutableMap<Section, MutableList<String>>, look: ElementLook) {
        val away = listOf(Section.PURSE, Section.BANK).filter { look.value(it.part, StyleProp.HIDE_DUNGEON) == "true" }
        if (away.isNotEmpty() && rows.values.any { lines -> lines.any(LineFormat::inDungeon) }) away.forEach(rows::remove)
        if (look.value(Section.SLAYER.part, StyleProp.HIDE_OUTSIDE_SLAYER) == "true" &&
            rows[Section.AREA]?.none { it.trim() != SectionRules.RIFT && LineFormat.inSlayerArea(it) } == true
        ) {
            rows.remove(Section.SLAYER)
            rows.remove(Section.SLAYER_STATS)
        }
    }

    /** Sorts whole events. The lines below an event and the blank line above it move with it. */
    fun sortedEvents(lines: List<String>): MutableList<String> {
        val events = ArrayList<MutableList<String>>()
        var blank = false
        for (line in lines) {
            if (line.isEmpty()) {
                blank = true
                continue
            }
            if (events.isEmpty() || LineFormat.isEvent(line)) events += ArrayList<String>()
            if (blank) events.last() += ""
            events.last() += line
            blank = false
        }
        events.sortBy { event -> LineFormat.eventPriority(event.first { it.isNotEmpty() }) }
        return events.flatten().toMutableList().also { if (blank) it += "" }
    }

    /** Null when the line is hidden. The compact option of the section wins over [globalCompact]. */
    private fun format(section: Section, line: String, values: Map<String, String>?, globalCompact: Boolean): String? {
        if (values?.get(StyleProp.PERKS.key) == "false" && LineFormat.perk(line)) return null
        if (values?.get(StyleProp.SHOW_LEADER.key) == "false" && line.startsWith("Party Leader:", true)) return null
        val compact = when (values?.get(StyleProp.COMPACT.key)) {
            "true" -> true
            "false" -> false
            else -> globalCompact && section in compactable
        }
        val formatted = when {
            (section == Section.TIME || section == Section.CLOCK) && values?.get(StyleProp.CLOCK_24.key) == "true" -> LineFormat.clock(line)
            section == Section.LOBBY && values != null -> LineFormat.date(line, values[StyleProp.DATE_ORDER.key])
            section == Section.PET && values?.get(StyleProp.SHOW_LEVEL.key) == "false" -> LineFormat.withoutLevel(line)
            section == Section.OTHER && values?.get(StyleProp.MARK_UNKNOWN.key) == "true" && line.isNotEmpty() -> "[?] $line"
            compact -> LineFormat.compact(line)
            else -> line
        }
        val label = values?.get(StyleProp.PREFIX.key)?.trim()?.take(MAX_LABEL)?.let(ColorCodes::paint).orEmpty()
        val rename = if (section == Section.PURSE && formatted.startsWith("Piggy:") &&
            values?.get(StyleProp.PIGGY_LABEL.key) == "purse" && label.isEmpty()
        ) "Purse" else label
        return if (section.hasLabel) LineFormat.label(formatted, rename) else formatted
    }

    /** Removes blank rows that ended up next to each other after sorting. [trim] also removes those at the top and the bottom. */
    private fun separated(ordered: List<Pair<Section, String>>, separators: String, trim: Boolean): List<Pair<Section, String>> {
        val result = ArrayList<Pair<Section, String>>()
        for (row in ordered) {
            if (row.second.isEmpty() && (trim && result.isEmpty() || separators == "one" && result.lastOrNull()?.second == "")) continue
            result.add(row)
        }
        if (trim) while (result.lastOrNull()?.second == "") result.removeAt(result.lastIndex)
        return result
    }
}
