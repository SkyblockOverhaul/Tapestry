package net.sbo.tapestry.skyblock.text

/** The values a text can show. A text names one as `{key}`. Saved texts hold the keys, so never rename one. */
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
    PLAYER("player", "Your name", "Player"),
    CLOCK("clock", "Real time", "20:15"),
    FPS("fps", "FPS", "144"),
    PING("ping", "Ping", "45"),
    TPS("tps", "Server TPS", "20.0"),
    X("x", "X position", "0"),
    Y("y", "Y position", "70"),
    Z("z", "Z position", "0");

    val token = "{$key}"

    companion object {
        private val pattern = Regex("""\{([a-z]+)}""")
        private val byKey = entries.associateBy { it.key }

        /** Unknown names stay as they are, so a typo is easy to see. */
        fun fill(text: String, value: (Placeholder) -> String): String {
            if ('{' !in text) return text
            return pattern.replace(text) { match -> byKey[match.groupValues[1]]?.let(value) ?: match.value }
        }

        fun isLive(text: String): Boolean = '{' in text && pattern.findAll(text).any { it.groupValues[1] in byKey }
    }
}
