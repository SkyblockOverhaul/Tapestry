package net.sbo.tapestry.skyblock.tablist

/** One block of the info columns: a title line like `Area: Hub` and the indented lines below it. */
internal class TabWidget(val key: String, val title: TabLine) {
    val lines = ArrayList<TabLine>()
}

/** A list of people like Players, Guests or Party. */
internal class TabPeople(var title: TabLine) {
    val lines = ArrayList<TabLine>()

    /** The lines per player. Indented details like ` Ultimate: Ready` belong to the player above them. */
    val members: List<List<TabLine>>
        get() {
            val result = ArrayList<ArrayList<TabLine>>()
            for (line in lines) {
                val detail = line.indented && ':' in line.text && TabContent.level(line) == 0
                if (detail && result.isNotEmpty()) result.last() += line else result += arrayListOf(line)
            }
            return result
        }

    /** Everyone in the lobby. Hypixel lists 38 players at most, only the heading counts all of them. */
    val total get() = maxOf(members.size, count.find(title.text)?.groupValues?.get(1)?.toIntOrNull() ?: 0)

    private companion object {
        val count = Regex("""\((\d+)\)$""")
    }
}

/**
 * The Hypixel player list split into people and widgets. Hypixel fills a grid of columns with 20 lines.
 * The first line of each column is its heading. Widget titles start at the left edge and their lines are indented.
 */
internal class TabContent(val people: List<TabPeople>, val widgets: List<TabWidget>) {
    companion object {
        /** Key of the people card in the order list. */
        const val PLAYERS = "players"
        private const val COLUMN = 20
        private const val GRID = 80
        private const val KEY_LENGTH = 32
        private val peopleHeading = Regex("""(?:Players|Guests|Coop|Co-op|Party|Guild|Friends|Island|Visitors|Online)\s*\(\d+\)""", RegexOption.IGNORE_CASE)
        private val infoHeading = Regex("""(?:(?:Account|Server|Player|Profile)\s+)?Info""", RegexOption.IGNORE_CASE)
        private val outside = Regex("""[^a-z]+""")

        /** Icons may stand around the level, some players have an emblem there. */
        private val level = Regex("""^[^\w\[]*\[(\d{1,4})][^\w\s\[]*\s*""")
        private val brackets = Regex("""\[[^]]*]""")
        private val name = Regex("""[A-Za-z0-9_]{2,16}""")

        /** Stable name of a widget. Counts and values do not matter, so `Active Effects: (40)` stays the same widget. */
        fun key(title: String) =
            title.substringBefore(':').substringBefore('(').lowercase().replace(outside, "-").take(KEY_LENGTH).trim('-').ifEmpty { "other" }

        /** The name shown in the editor list. */
        fun title(key: String) = key.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercaseChar) }

        /** End of the level in front of a player in [TabLine.raw], or 0 without one. */
        fun levelEnd(line: TabLine) = level.find(line.text)?.let { it.range.last + 1 + line.raw.length - line.raw.trimStart().length } ?: 0

        fun level(line: TabLine) = level.find(line.text)?.groupValues?.get(1)?.toIntOrNull() ?: 0

        /** The first word that can be a player name. Levels, ranks and badges in brackets are skipped. */
        fun playerName(line: TabLine) = name.find(line.text.replace(brackets, " "))?.value.orEmpty()

        /** True for a player entry. Without a display name the entry shows only the name of its profile. */
        fun isPerson(line: TabLine) = !line.indented && (level(line) > 0 || line.profile?.name == line.text)

        /** True when [own] stands in the line as a whole word. */
        fun isSelf(line: TabLine, own: String) = mentions(line.text, own)

        /** True when [text] names [own] as a whole word. */
        fun mentions(text: String, own: String): Boolean {
            val at = text.indexOf(own)
            if (at < 0 || own.isEmpty()) return false
            fun joins(c: Char?) = c != null && (c == '_' || c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9')
            return !joins(text.getOrNull(at - 1)) && !joins(text.getOrNull(at + own.length))
        }

        /** [stored] keys first, then the others in the order of [present]. */
        fun ordered(stored: List<String>, present: Collection<String>): List<String> =
            stored.filter { it in present } + present.filter { it !in stored }

        /** [keys] in their new order. Stored keys that are not listed right now keep their place between them. */
        fun reorder(stored: List<String>, keys: List<String>): List<String> {
            val next = keys.iterator()
            val moved = stored.map { if (it in keys && next.hasNext()) next.next() else it }
            return moved + next.asSequence()
        }

        /**
         * Players without a heading above them still count as people. That happens for a moment while a lobby loads.
         * They never become widgets.
         */
        fun parse(source: List<TabLine>): TabContent {
            val people = LinkedHashMap<String, TabPeople>()
            val widgets = LinkedHashMap<String, TabWidget>()
            var group: TabPeople? = null
            var current: TabWidget? = null
            fun start(line: TabLine): TabWidget {
                val base = key(line.text)
                var unique = base
                var n = 2
                while (unique in widgets) unique = "$base-${n++}"
                return TabWidget(unique, line).also { widgets[unique] = it }
            }
            for ((index, line) in source.withIndex()) {
                val column = source.size == GRID && index % COLUMN == 0
                when {
                    line.blank -> current = null
                    peopleHeading.matches(line.text) -> {
                        group = people.getOrPut(key(line.text)) { TabPeople(line) }.also { it.title = line }
                        current = null
                    }
                    infoHeading.matches(line.text) -> {
                        group = null
                        current = null
                    }
                    group != null && (!column || isPerson(line)) -> group.lines += line
                    isPerson(line) -> people.getOrPut(PLAYERS) { TabPeople(TabLine(listOf(TextPart("Players")))) }.lines += line
                    else -> {
                        group = null
                        val open = current ?: widgets.values.lastOrNull()
                        if (line.indented && open != null) {
                            open.lines += line
                            current = open
                        } else current = start(line)
                    }
                }
            }
            return TabContent(people.values.toList(), widgets.values.toList())
        }
    }
}
