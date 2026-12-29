package net.sbo.tapestry.skyblock.scoreboard

/**
 * One line cut into its label and its value.
 *
 * @property parts Every piece of the line in its new order and whether it is the label.
 * @property moved True when the line reads different than before.
 */
internal class LabelText private constructor(val parts: List<Pair<String, Boolean>>, val moved: Boolean) {
    companion object {
        /** @param order `after` puts the value first and `off` leaves the label out. Null for a line without a label. */
        fun of(section: Section, line: String, order: String?): LabelText? {
            if (!section.hasLabel || LineFormat.perk(line)) return null
            val colon = line.indexOf(':')
            if (colon <= 0 || line.first() == ' ') return null
            val label = line.substring(0, colon)
            val value = line.substring(colon + 1).trimStart()
            return when (order) {
                "after" -> LabelText(listOf("$value " to false, label to true), true)
                "off" -> LabelText(listOf(value to false), true)
                else -> LabelText(listOf("$label: " to true, value to false), false)
            }
        }
    }
}
