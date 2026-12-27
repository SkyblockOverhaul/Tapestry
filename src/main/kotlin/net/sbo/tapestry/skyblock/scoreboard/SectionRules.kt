package net.sbo.tapestry.skyblock.scoreboard

/** Sorts the lines of the server sidebar into sections. Lines without an own marker follow the line above them. */
internal object SectionRules {
    private val date = Regex("""\d+/\d+/\d+|Spring|Summer|Autumn|Winter""")
    private val time = Regex("""\d+:\d+(?:am|pm)""", RegexOption.IGNORE_CASE)

    /** [group] is the section for a line without an own marker, see [following]. */
    fun classify(line: String, group: Section) = when {
        line.contains("hypixel.net", true) -> Section.FOOTER
        line.startsWith("Purse:") || line.startsWith("Piggy:") -> Section.PURSE
        line.startsWith("Bits Available:", true) -> Section.BITS_AVAILABLE
        line.startsWith("Gems:") -> Section.GEMS
        line.startsWith("Bits:") -> Section.BITS
        line.startsWith("Bank:") -> Section.BANK
        line.startsWith("Objective", true) -> Section.OBJECTIVE
        line.contains("Slayer Quest", true) -> Section.SLAYER
        LineFormat.isEvent(line) -> Section.EVENT
        line.startsWith('\u23e3') || line.startsWith('\u0444') -> Section.AREA
        date.containsMatchIn(line) -> Section.DATE
        time.containsMatchIn(line) -> Section.TIME
        else -> group
    }

    /** Gives every line with its section to [use]. A blank line has none, it also ends the group above it. */
    inline fun each(lines: List<String>, use: (section: Section?, line: String) -> Unit) {
        var group = Section.OTHER
        for (line in lines) {
            val section = if (line.isEmpty()) null else classify(line, group)
            group = if (section == null) Section.OTHER else following(section)
            use(section, line)
        }
    }

    /** The section of an unmarked line below this one. The location always sits below the time, so any icon in front of it works. */
    fun following(section: Section) = when (section) {
        Section.OBJECTIVE, Section.SLAYER, Section.EVENT -> section
        Section.TIME -> Section.AREA
        else -> Section.OTHER
    }
}
