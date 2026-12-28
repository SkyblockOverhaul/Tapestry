package net.sbo.tapestry.skyblock.text

/**
 * The values a text can show. A text names one as `{key}`, and [EFFECT] also needs the name of the effect, like `{effect:glowy}`.
 * Saved texts hold the keys, so never rename one.
 */
internal enum class Placeholder(val key: String, val title: String, val sample: String) {
    PURSE("purse", "Purse", "12,345"),
    BITS("bits", "Bits", "500"),
    BANK("bank", "Bank", "1.2M"),
    GEMS("gems", "Gems", "100"),
    AREA("area", "Location", "Village"),
    ISLAND("island", "Island", "Hub"),
    TIME("time", "SkyBlock time", "7:30pm"),
    DATE("date", "SkyBlock date", "Late Winter 24th"),
    PROFILE("profile", "Profile", "Apple"),
    PET("pet", "Pet", "[Lvl 100] Griffin"),
    POWER("power", "Accessory power", "Silky"),
    MAYOR("mayor", "Mayor", "Diana"),
    GUMMY("gummy", "Gummy bear time", "58m"),
    GOD_POTION("godpot", "God Potion time", "1d 4h"),
    EFFECT("effect", "Time of an effect", "43m"),
    PLAYER("player", "Your name", "Player"),
    CLOCK("clock", "Real time", "20:15"),
    FPS("fps", "FPS", "144"),
    PING("ping", "Ping", "45"),
    TPS("tps", "Server TPS", "20.0"),
    X("x", "X position", "0"),
    Y("y", "Y position", "70"),
    Z("z", "Z position", "0");

    val hint get() = if (this == GUMMY || this == GOD_POTION || this == EFFECT) "$token needs the effects widget in /tab with an Effect Amount above 0" else token
    val token get() = if (this == EFFECT) "{$key:glowy}" else "{$key}"

    companion object {
        private val pattern = Regex("""\{([a-z]+)(?::([^{}|]+))?}""")
        private val byKey = entries.associateBy { it.key }

        private fun of(match: MatchResult) = byKey[match.groupValues[1]]?.takeIf { match.groupValues[2].isNotBlank() == (it == EFFECT) }

        /** Unknown names stay as they are, so a typo is easy to see. The second text for [value] is the part behind the colon. */
        fun fill(text: String, value: (Placeholder, String) -> String): String {
            if ('{' !in text) return text
            return pattern.replace(text) { match -> of(match)?.let { value(it, match.groupValues[2]) } ?: match.value }
        }

        fun isLive(text: String): Boolean = '{' in text && pattern.findAll(text).any { of(it) != null }
    }
}
