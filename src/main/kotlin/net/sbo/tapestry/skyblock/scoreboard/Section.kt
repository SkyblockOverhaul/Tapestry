package net.sbo.tapestry.skyblock.scoreboard

/**
 * The groups of lines on the scoreboard. The order here is the default order on the board. The names are stored in the layout.
 *
 * @property title The name in the editor. It is also the label of a line from the tab list that has none.
 * @property color The default shown in the Colors tab. It mirrors skyblock.css.
 * @property tab True for sections only the tab list has. They can also be separate elements.
 */
internal enum class Section(val title: String, val color: String, val tab: Boolean = false) {
    TITLE("Title", "#ffda61ff"), DATE("Date and lobby", "#a7abb2ff"), TIME("Time", "#dbdee1ff"),
    AREA("Location", "#78d6edff"), PURSE("Purse", "#ffc966ff"), BITS("Bits", "#78d6edff"), BANK("Bank", "#dbdee1ff"),
    GEMS("Gems", "#78d6edff"), BITS_AVAILABLE("Bits available", "#78d6edff"),
    OBJECTIVE("Objective", "#dbdee1ff"), SLAYER("Slayer", "#dbdee1ff"), EVENT("Events", "#dbdee1ff"),
    PROFILE("Profile", "#78d6edff", true), PET("Pet", "#ffc966ff", true), POWER("Accessory Power", "#dbdee1ff", true),
    POWDER("Powder", "#78d6edff", true), MAYOR("Mayor", "#ffda61ff", true), MINISTER("Minister", "#ffda61ff", true),
    PARTY("Party", "#dbdee1ff", true), SLAYER_LEVEL("Slayer level", "#dbdee1ff", true),
    OTHER("Other lines", "#dbdee1ff"), CUSTOM("Custom lines", "#dbdee1ff"), FOOTER("Footer", "#ffc966ff");

    val part = "section." + name

    val hasLabel get() = when (this) {
        PURSE, BITS, BANK, GEMS, BITS_AVAILABLE, PROFILE, PET, PARTY, MAYOR, MINISTER, POWER, SLAYER_LEVEL -> true
        else -> false
    }

    companion object {
        /** The balances that also stand in the tab list. */
        val balances = listOf(BANK, GEMS, BITS_AVAILABLE)

        /** The lines that can end with a gain like `(+20)`. */
        val gaining = listOf(PURSE, BITS)

        fun ordered(keys: List<String>) = (keys.mapNotNull { key -> entries.find { it.name == key } } + entries).distinct()
    }
}
