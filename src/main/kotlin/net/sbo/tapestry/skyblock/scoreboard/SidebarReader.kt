package net.sbo.tapestry.skyblock.scoreboard

import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.Scoreboard

/** Reads the lines of the server scoreboard into their sections. Runs only after a change, see [Sidebar.refresh]. */
internal object SidebarReader {
    /**
     * Reads the title and every line, sorted into sections by [SectionRules]. A blank line becomes an empty text in front of the line below it.
     *
     * @param separators How many blank lines stay in a row: `all`, `one`, or none with any other value.
     * @param gains False cuts a coin gain like `(+500)` from the purse and the bits.
     */
    fun read(board: Scoreboard, objective: Objective, separators: String?, gains: Boolean): MutableMap<Section, MutableList<String>> {
        val rows = mutableMapOf<Section, MutableList<String>>()
        rows[Section.TITLE] = mutableListOf(SidebarLines.clean(objective.displayName.string))
        var blanks = 0
        var last = Section.TITLE
        SectionRules.each(SidebarLines.read(board, objective)) { section, line ->
            if (section == null) {
                if (separators == "all" || separators == "one" && blanks == 0) blanks++
                return@each
            }
            val text = if (!gains && section in Section.gaining) LineFormat.withoutGain(line) else line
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
        return rows
    }

    fun sample(): MutableMap<Section, MutableList<String>> = mutableMapOf(
        Section.TITLE to mutableListOf("SKYBLOCK"),
        Section.AREA to mutableListOf("Your Island"),
        Section.PURSE to mutableListOf("Purse: 12,345"),
        Section.BITS to mutableListOf("Bits: 500")
    )
}
