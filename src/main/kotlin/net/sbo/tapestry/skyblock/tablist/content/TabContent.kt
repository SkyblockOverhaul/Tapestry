package net.sbo.tapestry.skyblock.tablist.content

/**
 * The Hypixel player list split into people and widgets. Hypixel fills a grid of columns with 20 lines.
 * The first line of each column is its heading. Widget titles start at the left edge and their lines are indented.
 */
internal class TabContent(val people: List<TabPeople>, val widgets: List<TabWidget>) {
    companion object {
        const val PLAYERS = "players"
        private const val COLUMN = 20

        /** Lines of the whole player list in SkyBlock. Only a list of this size has columns. */
        private const val GRID = 80

        private const val KEY_LENGTH = 32

        private val peopleHeading = Regex("""(?:Players|Guests|Coop|Co-op|Party|Guild|Friends|Island|Visitors|Online)\s*\(\d+\)""", RegexOption.IGNORE_CASE)
        private val infoHeading = Regex("""(?:(?:Account|Server|Player|Profile)\s+)?Info""", RegexOption.IGNORE_CASE)
        private val outside = Regex("""[^a-z]+""")

        /** Hypixel ends a full lobby with a line like `and 23 other players...` in the place of a name. */
        private val unlisted = Regex("""and ([\d,]+) (?:other|more) players?\W*""", RegexOption.IGNORE_CASE)

        /** Icons may stand around the level, some players have an emblem there. */
        private val level = Regex("""^[^\w\[]*\[(\d{1,4})][^\w\s\[]*\s*""")

        private val brackets = Regex("""\[[^]]*]""")
        private val name = Regex("""[A-Za-z0-9_]{2,16}""")

        /** Counts and values do not matter, so `Active Effects: (40)` stays the same widget. */
        fun key(title: String) =
            title.substringBefore(':').substringBefore('(').lowercase().replace(outside, "-").take(KEY_LENGTH).trim('-').ifEmpty { "other" }

        fun title(key: String) = key.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercaseChar) }

        fun levelEnd(line: TabLine) = level.find(line.text)?.let { it.range.last + 1 + line.raw.length - line.raw.trimStart().length } ?: 0

        fun level(line: TabLine) = level.find(line.text)?.groupValues?.get(1)?.toIntOrNull() ?: 0

        fun playerName(line: TabLine) = name.find(line.text.replace(brackets, " "))?.value.orEmpty()

        private fun unlistedIn(line: TabLine) = unlisted.matchEntire(line.text)?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull() ?: 0

        /** Without a display name the entry shows only the name of its profile. */
        fun isPerson(line: TabLine) = !line.indented && (level(line) > 0 || line.profile?.name == line.text)

        fun isSelf(line: TabLine, own: String) = mentions(line.text, own)

        /** Looks for a name as a whole word. Only the first place where it appears counts. */
        fun mentions(text: String, own: String): Boolean {
            val at = text.indexOf(own)
            if (at < 0 || own.isEmpty()) return false
            fun joins(c: Char?) = c != null && (c == '_' || c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9')
            return !joins(text.getOrNull(at - 1)) && !joins(text.getOrNull(at + own.length))
        }

        fun ordered(stored: List<String>, present: Collection<String>): List<String> =
            stored.filter { it in present }.distinct() + present.filter { it !in stored }

        /** Puts [keys] in their new order into the stored one. Keys that are not listed right now keep their place between the others. */
        fun reorder(stored: List<String>, keys: List<String>): List<String> {
            val next = keys.iterator()
            val moved = stored.map { if (it in keys && next.hasNext()) next.next() else it }
            return moved + next.asSequence()
        }

        /** Players without a heading above them still count as people. That happens for a moment while a lobby loads. */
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
                    group != null && unlisted.matches(line.text) -> group.unlisted = unlistedIn(line)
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
