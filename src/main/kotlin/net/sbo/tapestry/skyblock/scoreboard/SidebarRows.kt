package net.sbo.tapestry.skyblock.scoreboard

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.text.ColorCodes
import net.sbo.tapestry.skyblock.text.LiveValues
import net.sbo.tapestry.skyblock.text.Placeholder
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks

/** Turns the collected lines of every section into the rows the scoreboard shows. The options come from the style of the sections. */
internal object SidebarRows {
    private const val MAX_TEXT = 80
    private const val MAX_CUSTOM = 240
    private const val MAX_LABEL = 40

    private val customHeadTail = listOf(Section.TITLE, Section.FOOTER)
    private val customTexts = customHeadTail + Section.CUSTOM
    private val compactable = setOf(Section.PURSE, Section.BANK, Section.GEMS, Section.BITS, Section.BITS_AVAILABLE, Section.POWDER)

    /** Changes [rows] on the way. While [editing], values in own texts show a sample when the game has none. An empty text is a separator. */
    fun of(rows: MutableMap<Section, MutableList<String>>, look: ElementLook, order: List<Section>, hidden: Set<String>, editing: Boolean): List<Pair<Section, String>> {
        addCustom(rows, look, hidden, editing)
        applyRules(rows, look)
        val display = look.source[Looks.DISPLAY].orEmpty()
        val globalCompact = display[StyleProp.COMPACT.key] == "true"
        val ordered = order.flatMap { section ->
            val values = look.source[section.part]
            if (section.name in hidden) emptyList() else rows[section].orEmpty().mapNotNull { line ->
                format(section, line, values, globalCompact)?.let { section to it }
            }
        }
        val separators = display[StyleProp.SEPARATORS.key]
        return if (separators == "one" || separators == "all") separated(ordered, separators, display[StyleProp.TRIM_EDGES.key] != "false") else ordered
    }

    fun isLive(look: ElementLook): Boolean =
        customTexts.any { look.value(it.part, StyleProp.CUSTOM_TEXT)?.let(Placeholder::isLive) == true }

    /** Puts the own title and footer in place of the first server line and adds the custom lines, which are split at `|`. */
    private fun addCustom(rows: MutableMap<Section, MutableList<String>>, look: ElementLook, hidden: Set<String>, editing: Boolean) {
        fun text(section: Section, max: Int) = if (section.name in hidden) null
        else look.value(section.part, StyleProp.CUSTOM_TEXT)?.take(max)?.trim()?.let { LiveValues.fill(it, editing) }
        for (section in customHeadTail) {
            val text = text(section, MAX_TEXT)
            if (!text.isNullOrEmpty()) {
                val lines = rows.getOrPut(section) { mutableListOf() }
                val start = lines.indexOfFirst { it.isNotEmpty() }
                if (start < 0) lines.add(text) else lines[start] = text
            }
        }
        val custom = text(Section.CUSTOM, MAX_CUSTOM)
        if (!custom.isNullOrEmpty()) {
            val parts = custom.split('|').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.isNotEmpty()) rows[Section.CUSTOM] = parts.toMutableList()
        }
    }

    private fun applyRules(rows: MutableMap<Section, MutableList<String>>, look: ElementLook) {
        if (look.value(Section.PURSE.part, StyleProp.HIDE_DUNGEON) == "true" &&
            rows.values.any { lines -> lines.any(LineFormat::inDungeon) }
        ) rows.remove(Section.PURSE)
        if (look.value(Section.SLAYER.part, StyleProp.HIDE_OUTSIDE_SLAYER) == "true" &&
            rows[Section.AREA]?.none(LineFormat::inSlayerArea) == true
        ) rows.remove(Section.SLAYER)
        if (look.value(Section.EVENT.part, StyleProp.SORT_EVENTS) != "false") {
            rows[Section.EVENT]?.takeIf { it.size > 1 }?.let { rows[Section.EVENT] = sortedEvents(it) }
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
            section == Section.TIME && values?.get(StyleProp.CLOCK_24.key) == "true" -> LineFormat.clock(line)
            section == Section.DATE && values != null -> LineFormat.date(line, values[StyleProp.DATE_ORDER.key])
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
