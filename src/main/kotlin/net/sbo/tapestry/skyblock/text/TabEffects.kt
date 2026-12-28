package net.sbo.tapestry.skyblock.text

import net.minecraft.client.Minecraft
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.skyblock.scoreboard.TabSections

/** How long the effects in the player list still last. Hypixel only lists them while the effects widget in `/tab` shows some. */
internal object TabEffects {
    /** Lines like `Smoldering Polarization I: 58s`, `Century Cakes: 35h (14/20)` or `Repellent: MAX (12s)`. */
    private val line = Regex("""(.+?):?\s+\(?(\d+[dhms](?:\s?\d+[dhms])*)\)?(?:\s+\(.*\))?""")
    private var cached: Map<String, String>? = null

    fun invalidate() {
        cached = null
    }

    fun time(name: String): String? {
        if (name.isBlank()) return null
        val mc = Minecraft.getInstance()
        val times = cached ?: parse(TabSections.entries(mc).map { it.tabListDisplayName?.string.orEmpty() }).also { if (mc.player != null) cached = it }
        return find(times, name)
    }

    /** The time by the name of the effect. */
    fun parse(lines: List<String>): Map<String, String> = lines.mapNotNull { raw ->
        line.matchEntire(LineFormat.stripFormatting(raw).trim())?.let { it.groupValues[1] to it.groupValues[2] }
    }.toMap()

    /** A part of the name is enough. */
    fun find(times: Map<String, String>, name: String) = times.entries.firstOrNull { it.key.contains(name.trim(), true) }?.value
}
