package net.sbo.tapestry.skyblock.scoreboard

/**
 * The groups of lines on the scoreboard. The order here is the default order on the board. The names are stored in the layout.
 *
 * @property title The name in the editor. It is also the label of a line from the tab list that has none.
 * @property color The default shown in the Colors tab. It mirrors skyblock.css.
 * @property tab True for sections only the tab list has. They can also be separate elements.
 * @property extra True for sections the server never sends as a line of the scoreboard, see [net.sbo.tapestry.skyblock.scoreboard.source.BoardSources].
 */
internal enum class Section(val title: String, val color: String, val tab: Boolean = false, val extra: Boolean = false) {
    TITLE("Title", "#ffda61ff"), LOBBY("Lobby", "#a7abb2ff"), DATE("Date", "#a7abb2ff"), TIME("Time", "#dbdee1ff"),
    CLOCK("Real time", "#a7abb2ff", extra = true), ISLAND("Island", "#88db8eff", extra = true), AREA("Location", "#78d6edff"),
    PLAYERS("Players", "#7c9cf5ff", extra = true), PURSE("Purse", "#ffc966ff"), MOTES("Motes", "#e58cf0ff"), BITS("Bits", "#78d6edff"),
    BANK("Bank", "#dbdee1ff"), GEMS("Gems", "#78d6edff"), BITS_AVAILABLE("Bits available", "#78d6edff"), BRASS("Brass", "#ff8a7aff"),
    SOWDUST("Sowdust", "#6fbf73ff"), KERNELS("Kernels", "#ffc966ff"), NORTH_STARS("North Stars", "#e58cf0ff"),
    SOULFLOW("Soulflow", "#4fb8c4ff", extra = true), HEAT("Heat", "#ff8a7aff"), COLD("Cold", "#92dcffff"),
    STATS("Values in one line", "#dbdee1ff", extra = true), LEVEL("SkyBlock level", "#dbdee1ff", extra = true),
    COOKIE("Cookie Buff", "#e58cf0ff", extra = true), GOD_POTION("God Potion", "#ff8a7aff", extra = true),
    OBJECTIVE("Objective", "#dbdee1ff"), SLAYER("Slayer", "#dbdee1ff"), SLAYER_STATS("Slayer stats", "#dbdee1ff", extra = true),
    QUIVER("Quiver", "#dbdee1ff", extra = true), EVENT("Events", "#dbdee1ff"),
    PROFILE("Profile", "#78d6edff", true), PET("Pet", "#ffc966ff", true), POWER("Accessory Power", "#dbdee1ff", true),
    TUNINGS("Tunings", "#dbdee1ff", extra = true), POWDER("Powder", "#78d6edff", true), MAYOR("Mayor", "#ffda61ff", true),
    MINISTER("Minister", "#ffda61ff", true), PARTY("Party", "#dbdee1ff", true), SLAYER_LEVEL("Slayer level", "#dbdee1ff", true),
    WIDGETS("Tab widgets", "#dbdee1ff", extra = true), WIDGETS_2("Tab widgets 2", "#dbdee1ff", extra = true),
    WIDGETS_3("Tab widgets 3", "#dbdee1ff", extra = true), WIDGETS_4("Tab widgets 4", "#dbdee1ff", extra = true),
    OTHER("Other lines", "#dbdee1ff"), CUSTOM("Custom lines", "#dbdee1ff"), FOOTER("Footer", "#ffc966ff");

    val part = "section." + name

    /** True for a section that only shows once the user turned it on. */
    val optional get() = tab || extra

    val hasLabel get() = when (this) {
        PURSE, BITS, BANK, GEMS, BITS_AVAILABLE, PROFILE, PET, PARTY, MAYOR, MINISTER, POWER, SLAYER_LEVEL, PLAYERS, MOTES, BRASS, SOWDUST, KERNELS,
        NORTH_STARS, SOULFLOW, HEAT, COLD, LEVEL, COOKIE, GOD_POTION, QUIVER, TUNINGS -> true
        else -> false
    }

    /** Put in front of a widget in the settings that stands at another place than [WIDGETS]. Empty for every other section. */
    val widgetPlace get() = when (this) {
        WIDGETS_2 -> "2:"
        WIDGETS_3 -> "3:"
        WIDGETS_4 -> "4:"
        else -> ""
    }

    companion object {
        /** One widget can stand at the top and another one at the bottom. */
        val widgets = listOf(WIDGETS, WIDGETS_2, WIDGETS_3, WIDGETS_4)

        fun widgetsAt(place: String, all: List<String>) =
            if (place.isEmpty()) all.filter { ':' !in it } else all.filter { it.startsWith(place) }.map { it.removePrefix(place) }

        /** The balances that also stand in the tab list. */
        val balances = listOf(BANK, GEMS, BITS_AVAILABLE)

        /** The values that can end with a change like `(+20)`. */
        val gaining = listOf(PURSE, MOTES, BITS, BANK, GEMS, BRASS, SOWDUST, KERNELS, NORTH_STARS, SOULFLOW)

        /** What [STATS] can show, in its default order. */
        val stats = listOf(PURSE, MOTES, BANK, BITS, BRASS, SOWDUST, GEMS, HEAT, COLD, NORTH_STARS, SOULFLOW, KERNELS)

        /** A section the stored order does not know yet goes behind its neighbor from the default order. */
        fun ordered(keys: List<String>): List<Section> {
            val result = keys.mapNotNullTo(ArrayList()) { key -> entries.find { it.name == key } }
            if (result.isEmpty()) return entries
            for ((i, section) in entries.withIndex()) {
                if (section in result) continue
                val before = if (i == 0) -1 else result.indexOf(entries[i - 1])
                result.add(before + 1, section)
            }
            return result.distinct()
        }
    }
}
