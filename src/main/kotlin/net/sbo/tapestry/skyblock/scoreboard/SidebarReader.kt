package net.sbo.tapestry.skyblock.scoreboard

import net.minecraft.network.chat.Component

/** Reads the lines of the server scoreboard into their sections. Runs only after a change, see [Sidebar.refresh]. */
internal object SidebarReader {
    /** @property events The lines of [Section.EVENT] once more, by their kind and without blank ones. */
    class Lines(val rows: MutableMap<Section, MutableList<String>>, val events: MutableMap<EventKind, MutableList<String>> = LinkedHashMap())

    /** Other events have these lines too. */
    private val inKuudra = listOf("Time Elapsed:", "Starting in:")

    /** Collects events. A line that fits several kinds, like a time, stays with the event above it. */
    private class Events(val found: MutableMap<EventKind, MutableList<String>>) {
        private var last: EventKind? = null
        private var follow = 0

        fun add(line: String) {
            val previous = last
            val shared = previous == EventKind.KUUDRA && inKuudra.any(line.trimStart()::startsWith)
            val kind = if (previous != null && (shared || follow > 0 || line.trimStart().startsWith("Time Left:"))) previous else EventKind.of(line) ?: previous ?: EventKind.OTHER
            follow = maxOf(follow - 1, EventKind.following(line))
            last = kind
            found.getOrPut(kind) { ArrayList() }.add(line)
        }

        fun gap() {
            last = null
            follow = 0
        }
    }

    fun read(title: Component, lines: List<Component>, separators: String?, outside: Boolean) =
        sort(SidebarLines.clean(title.string), lines.map { SidebarLines.clean(it.string) }, separators, outside)

    /**
     * Sorts the title and every line into sections by [SectionRules]. A blank line becomes an empty text in front of the line below it.
     *
     * @param separators How many blank lines stay in a row: `all`, `one`, or none with any other value.
     * @param outside True in lobbies and other games. Their lines have no section and keep their order.
     */
    fun sort(title: String, source: List<String>, separators: String?, outside: Boolean = false): Lines {
        val rows = mutableMapOf<Section, MutableList<String>>()
        val result = Lines(rows)
        val events = Events(result.events)
        rows[Section.TITLE] = mutableListOf(title)
        var blanks = 0
        var last = Section.TITLE
        SectionRules.each(source) { found, line ->
            val section = if (outside && found != null && found != Section.FOOTER) Section.OTHER else found
            if (section == null) {
                events.gap()
                if (separators == "all" || separators == "one" && blanks == 0) blanks++
                return@each
            }
            val text = if (section in Section.gaining) LineFormat.withoutGain(line) else line
            if (section == Section.EVENT) events.add(text)
            val lines = rows.getOrPut(section) { mutableListOf() }
            repeat(blanks) { lines.add("") }
            blanks = 0
            lines.add(text)
            last = section
        }
        if (blanks > 0) {
            val tail = rows.getValue(last)
            repeat(blanks) { tail.add("") }
        }
        return result
    }

    fun sample() = Lines(mutableMapOf(
        Section.TITLE to mutableListOf("SKYBLOCK"),
        Section.AREA to mutableListOf("Your Island"),
        Section.PURSE to mutableListOf("Purse: 12,345"),
        Section.BITS to mutableListOf("Bits: 500")
    ))
}
