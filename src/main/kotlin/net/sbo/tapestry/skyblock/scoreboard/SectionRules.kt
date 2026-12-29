package net.sbo.tapestry.skyblock.scoreboard

/** Sorts the lines of the server sidebar into sections. Lines without an own marker follow the line above them. */
internal object SectionRules {
    private val lobby = Regex("""\d+/\d+/\d+""")
    private val date = Regex("""\b(?:Spring|Summer|Autumn|Winter)\b""")
    private val time = Regex("""\d+:\d+(?:am|pm)""", RegexOption.IGNORE_CASE)
    private val visitors = Regex("""\W*\(\d+/\d+\)\W*""")

    /** The Rift has no time, there the location follows this line. */
    const val RIFT = "Rift Dimension"
    private val starts = listOf(
        "Purse:" to Section.PURSE, "Piggy:" to Section.PURSE, "Bits Available:" to Section.BITS_AVAILABLE, "Gems:" to Section.GEMS,
        "Bits:" to Section.BITS, "Bank:" to Section.BANK, "Motes:" to Section.MOTES, "Copper:" to Section.BRASS, "Brass:" to Section.BRASS,
        "Sowdust:" to Section.SOWDUST, "Kernels:" to Section.KERNELS, "North Stars:" to Section.NORTH_STARS, "Heat:" to Section.HEAT, "Cold:" to Section.COLD,
        "Objective" to Section.OBJECTIVE, "Quest" to Section.OBJECTIVE, "Plot -" to Section.AREA, "Slayer:" to Section.SLAYER
    )

    /** [group] is the section for a line without an own marker, see [following]. */
    fun classify(line: String, group: Section): Section {
        starts.firstOrNull { line.startsWith(it.first, true) }?.let { return it.second }
        return when {
            line.contains("hypixel.net", true) -> Section.FOOTER
            line.contains("Slayer Quest", true) -> Section.SLAYER
            line.startsWith('⏣') || line.startsWith('ф') || line.trim() == RIFT || visitors.matches(line) || group == Section.AREA -> Section.AREA
            lobby.containsMatchIn(line) -> Section.LOBBY
            EventKind.of(line) != null || LineFormat.isEvent(line) -> Section.EVENT
            date.containsMatchIn(line) -> Section.DATE
            time.containsMatchIn(line) -> Section.TIME
            else -> group
        }
    }

    /** Gives every line with its section to [use]. A blank line has none, it also ends the group above it. */
    inline fun each(lines: List<String>, use: (section: Section?, line: String) -> Unit) {
        var group = Section.OTHER
        for (line in lines) {
            val section = if (line.isEmpty()) null else classify(line, group)
            group = if (section == null) Section.OTHER else if (line.trim() == RIFT) Section.AREA else following(section)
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
