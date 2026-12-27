package net.sbo.tapestry.skyblock.statbars

/** What a stat shows. Only Health offers hearts in place of the bar. */
internal enum class StatMode {
    TEXT, BAR, BOTH, HEARTS, VALUE_HEARTS;

    val value get() = this == TEXT || this == BOTH || this == VALUE_HEARTS
    val hearts get() = this == HEARTS || this == VALUE_HEARTS

    companion object {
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
