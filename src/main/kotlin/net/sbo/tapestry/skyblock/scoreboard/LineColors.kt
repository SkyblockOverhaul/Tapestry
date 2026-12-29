package net.sbo.tapestry.skyblock.scoreboard

import net.sbo.tapestry.skyblock.Election

/**
 * Colors the parts of a finished line like Hypixel and Custom Scoreboard do. A line of the server keeps its own colors as long as no option
 * changed its text.
 *
 * @param server Finds the colored version of a plain server line.
 * @param people The mayor and the minister.
 * @param season True when the date has the color of its season.
 */
internal class LineColors(
    private val server: (String) -> String?, private val season: Boolean, private val people: List<Election.Person>
) {
    fun paint(section: Section, text: String): String = if (text.isEmpty()) text else when (section) {
        Section.LEVEL -> level(text)
        Section.BANK -> text.replace(" / ", "§7/§r")
        Section.BITS, Section.STATS -> text.replace("/", "§7/§r")
        Section.POWER -> amount.replace(text) { " §7(§6${it.groupValues[1]}§7)" }
        Section.TUNINGS -> tuning.replace(text) { "§" + (tuned[it.groupValues[2][0]] ?: 'e') + it.groupValues[2] + it.groupValues[1] + "§7" }
        Section.MAYOR, Section.MINISTER -> person(text)
        Section.ISLAND -> "§7⏣ §r$text"
        Section.TIME -> daytime(text)
        Section.DATE -> if (season) text else found(text)
        Section.TITLE, Section.FOOTER, Section.LOBBY, Section.AREA, Section.OBJECTIVE, Section.SLAYER, Section.EVENT, Section.OTHER, Section.PET, Section.PARTY, Section.POWDER,
        Section.WIDGETS, Section.WIDGETS_2, Section.WIDGETS_3, Section.WIDGETS_4 -> found(text)
        else -> text
    }

    /** The time always ends with the sun or the moon, whatever character the server used for it. */
    private fun daytime(text: String) = clock.replace(text.trim()) {
        val (time, hour, half) = it.destructured
        val now = if (half.isEmpty()) hour.toInt() else hour.toInt() % 12 + if (half == "pm") 12 else 0
        time + if (now in DAY) " §e☀" else " §b☽"
    }

    /** An event can stand here without the label the server gave it. */
    private fun found(text: String): String {
        val plain = text.trim()
        return server(plain) ?: server("Event: $plain")?.substringAfter(':')?.trimStart() ?: text
    }

    private fun level(text: String) = level.replace(text) { match ->
        val (level, now, next) = match.destructured
        val color = levels[(level.toInt() / LEVEL_STEP).coerceAtMost(levels.lastIndex)]
        "§8[§$color$level§8] §7(§b$now§3/§b$next§7)"
    }.substringAfter(": ")

    private fun person(text: String): String {
        if (LineFormat.perk(text)) {
            val name = text.drop(2)
            val owner = people.firstOrNull { person -> person.perks.any { name.startsWith(it.name) } }
            return "§7- §" + (persons[owner?.name] ?: 'e') + name
        }
        val timed = time.replace(text) { " §7(§e${it.groupValues[1].replace(" ", ", ")}§7)" }
        return people.fold(timed) { line, person -> line.replace(person.name, "§" + (persons[person.name] ?: 'e') + person.name + "§7") }
    }

    private companion object {
        const val LEVEL_STEP = 40
        val DAY = 6..18
        val clock = Regex("""^((\d{1,2})(?::\d{2})?(?: ?([ap]m))?)(?: *[^\w\s])?$""")

        /** The color of the SkyBlock level changes every 40 levels. */
        const val levels = "7fea2b39d56c4"
        val level = Regex("""\[(\d+)] ([\d,]+)/([\d,]+)(?: XP)?""")
        val amount = Regex(""" \(([\d,.]+[kKmM]?)\)$""")
        val time = Regex(""" \((\d+[dhms][^()]*)\)$""")
        val tuning = Regex("""([\d,.]*\d)([^\d\s,.])""")
        /** Hypixel draws a stat with its old character or with one of its resource pack. */
        val tuned = mapOf(
            '❤' to 'c', '\uE000' to 'c', '\uE010' to 'c', '❈' to 'a', '\uE008' to 'a', '\uE080' to 'a', '✦' to 'f', '\uE022' to 'f', '❁' to 'c', '\uE00D' to 'c',
            '✎' to 'b', '\uE003' to 'b', '\uE029' to 'b', '☣' to '9', '\uE02C' to '9', '\uE100' to '9', '☠' to '9', '\uE007' to '9', '⚔' to 'e', '\uE001' to 'e',
            '\uE050' to 'e'
        )
        val persons = mapOf(
            "Aatrox" to '3', "Cole" to 'e', "Diana" to '2', "Diaz" to '6', "Finnegan" to 'c', "Finny" to 'c', "Foxy" to 'd', "Marina" to 'b', "Paul" to 'c',
            "Derpy" to 'd', "Jerry" to 'd', "Scorpius" to 'd'
        )
    }
}
