package net.sbo.tapestry.skyblock.scoreboard

/** Sorts the lines of the server sidebar into sections. Lines without an own marker follow the line above them. */
internal object SectionRules {
    private val date = Regex("""\d+/\d+/\d+|Spring|Summer|Autumn|Winter""")
    private val time = Regex("""\d+:\d+(?:am|pm)""", RegexOption.IGNORE_CASE)

    /** The section of [line] without formatting codes. [group] is the result of [following] for the line above. */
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

    /**
     * The section of an unmarked line right below [section]. A blank line ends it.
     * The location always sits below the time, so it is found with any icon Hypixel puts in front of it.
     */
    fun following(section: Section) = when (section) {
        Section.OBJECTIVE, Section.SLAYER, Section.EVENT -> section
        Section.TIME -> Section.AREA
        else -> Section.OTHER
    }
}
