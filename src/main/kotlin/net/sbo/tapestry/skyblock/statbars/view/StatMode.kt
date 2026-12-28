package net.sbo.tapestry.skyblock.statbars.view

import net.sbo.tapestry.skyblock.statbars.stat.Stat

/** What a stat shows. Only Health offers hearts in place of the bar. */
internal enum class StatMode {
    TEXT, BAR, BOTH, HEARTS, VALUE_HEARTS;

    val value get() = this == TEXT || this == BOTH || this == VALUE_HEARTS
    val hearts get() = this == HEARTS || this == VALUE_HEARTS

    companion object {
        /** What [stat] shows with the stored [formats]. An older layout can still have a bar for a stat without one. */
        fun of(stat: Stat, formats: Map<String, String>) = if (stat.hasBar) from(formats[stat.name]) else TEXT

        fun from(value: String?) = when (value) {
            "BAR" -> BAR
            "BOTH" -> BOTH
            "HEARTS" -> HEARTS
            "VALUE_HEARTS" -> VALUE_HEARTS
            else -> TEXT
        }

        /** Hearts win over the bar. Without any graphic it is [TEXT], also when [value] is false. */
        fun of(value: Boolean, bar: Boolean, hearts: Boolean) = when {
            hearts -> if (value) VALUE_HEARTS else HEARTS
            bar -> if (value) BOTH else BAR
            else -> TEXT
        }
    }
}
