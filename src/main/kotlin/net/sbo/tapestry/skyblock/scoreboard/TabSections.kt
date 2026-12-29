package net.sbo.tapestry.skyblock.scoreboard

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.PlayerInfo
import net.sbo.tapestry.mixin.hud.TabOverlayAccessor
import net.sbo.tapestry.skyblock.scoreboard.source.ServerText

/** Finds the lines of the tab list that can stand on the scoreboard or in an own element. Reads them once after a change. */
internal object TabSections {
    private val fields = mapOf(
        "bank" to Section.BANK, "gems" to Section.GEMS, "bits available" to Section.BITS_AVAILABLE,
        "profile" to Section.PROFILE, "pet" to Section.PET, "active pet" to Section.PET,
        "accessory power" to Section.POWER, "power" to Section.POWER,
        "mithril powder" to Section.POWDER, "gemstone powder" to Section.POWDER, "glacite powder" to Section.POWDER,
        "mayor" to Section.MAYOR, "minister" to Section.MINISTER,
        "party" to Section.PARTY, "party leader" to Section.PARTY, "slayer level" to Section.SLAYER_LEVEL
    )

    private var cached: Map<Section, List<String>>? = null

    private var texts: List<String>? = null
    private var colors: Map<String, String>? = null

    fun invalidate() {
        cached = null
        texts = null
        colors = null
    }

    /** The player list in the order it shows. Minecraft can only sort it while there is a player. */
    fun entries(mc: Minecraft): List<PlayerInfo> =
        if (mc.player == null) emptyList() else (mc.gui.hud.tabList as TabOverlayAccessor).`tapestry$players`()

    /** The same lines without codes. A space in front stays. */
    fun plain(): List<String> {
        texts?.let { return it }
        val mc = Minecraft.getInstance()
        if (mc.player == null) return emptyList()
        return entries(mc).map { LineFormat.stripFormatting(it.tabListDisplayName?.string.orEmpty()).trimEnd() }.also { texts = it }
    }

    /** The lines with their color codes by their plain text. */
    fun colored(): Map<String, String> =
        colors ?: ServerText.byPlain(entries(Minecraft.getInstance()).mapNotNull { it.tabListDisplayName }).also { colors = it }

    fun read(): Map<Section, List<String>> {
        cached?.let { return it }
        if (Minecraft.getInstance().player == null) return emptyMap()
        return parse(plain()).also { cached = it }
    }

    /** Gives lines like `Pet: Griffin`. A value below its label joins it to one line and perks follow their mayor. */
    fun parse(lines: List<String>): Map<Section, List<String>> {
        val rows = linkedMapOf<Section, MutableList<String>>()
        var pending: Section? = null
        for (raw in lines) {
            val text = LineFormat.stripFormatting(raw).trim()
            val colon = text.indexOf(':')
            if (colon > 0) {
                val section = fields[text.substring(0, colon).lowercase()]
                if (section != null) {
                    val value = text.substring(colon + 1).trim()
                    pending = if (value.isEmpty() || section == Section.MAYOR || section == Section.MINISTER || section == Section.PARTY) section else null
                    if (value.isNotEmpty()) rows.getOrPut(section) { mutableListOf() }.add(text)
                    continue
                }
            }
            val group = pending ?: continue
            pending = null
            if (text.isEmpty() || colon >= 0) continue
            val groupRows = rows.getOrPut(group) { mutableListOf() }
            when {
                groupRows.isEmpty() -> groupRows.add(group.title + ": " + text)
                LineFormat.perk(text) -> {
                    groupRows.add(text)
                    pending = group
                }
            }
        }
        return rows
    }
}
