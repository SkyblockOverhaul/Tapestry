package net.sbo.tapestry.skyblock.scoreboard.source

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.sbo.tapestry.mixin.hud.TabOverlayAccessor
import net.sbo.tapestry.skyblock.area.Area
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.skyblock.scoreboard.TabSections
import net.sbo.tapestry.skyblock.tablist.content.TabContent
import net.sbo.tapestry.skyblock.tablist.content.TabLine
import net.sbo.tapestry.skyblock.tablist.content.TextPart

/** The player list as plain text for the scoreboard: its widgets with their lines, single values and the text below the list. */
internal object BoardTab {
    private val count = Regex("""\s*(?:Players|Party|Guests) \((\d+)\)\s*""", RegexOption.IGNORE_CASE)
    private val cookie = Regex("""Cookie Buff\s*\n\s*(\d[^\n]*)""")
    private val godPotion = Regex("""God Potion active!\s*(\d[^\n]*)""")

    /** An island without a headline for its players still lists them with their level. */
    private val player = Regex("""^\s*\[\d+] \w{1,16}""")
    private const val MEGA = "mega"
    private const val EXPIRED = "Expired"

    /** The lines [groups] belongs to. */
    private var source: List<String>? = null
    private var groups: Map<String, List<String>> = emptyMap()

    /** Every widget by the key [TabContent] gives it, the title first. */
    fun group(lines: List<String>): Map<String, List<String>> {
        val content = TabContent.parse(lines.map { TabLine(listOf(TextPart(it))) })
        return content.widgets.associate { widget -> widget.key to listOf(widget.title.text) + widget.lines.map { it.raw } }
    }

    fun widgets(): Map<String, List<String>> {
        val lines = TabSections.plain()
        if (lines !== source) {
            source = lines
            groups = group(lines)
        }
        return groups
    }

    /** The amounts of every currency of the skill trees. */
    fun powders(widgets: Map<String, List<String>>) = widgets.filterKeys { "powder" in it || "whisper" in it }.values.flatMap { lines -> lines.map { it.trim() } }.filter { it.any(Char::isDigit) }

    /** The text behind a label anywhere in the list, like `113,117` for `Soulflow`. */
    fun value(label: String): String? {
        val start = "$label:"
        return TabSections.plain().firstOrNull { it.trimStart().startsWith(start, true) }?.substringAfter(':')?.trim()?.ifEmpty { null }
    }

    private var below: Component? = null
    private var footer = ""

    /** Every packet brings a new footer, so the same one is not read twice. */
    private fun footer(): String {
        val next = (Minecraft.getInstance().gui.hud.tabList as TabOverlayAccessor).`tapestry$footer`()
        if (next !== below) {
            below = next
            footer = LineFormat.stripFormatting(next?.string.orEmpty())
        }
        return footer
    }

    /** The time an effect still has. Null while nothing mentions it, because the player list may not be complete yet. */
    private fun effect(label: String, listed: List<String>, footer: String, time: Regex): String? {
        val own = listed.firstOrNull { it.trimStart().startsWith("$label:", true) }?.substringAfter(':')?.trim()?.takeIf { it.any(Char::isDigit) }
        return own ?: time.find(footer)?.groupValues?.get(1)?.trim() ?: EXPIRED.takeIf { label in footer || listed.any { label in it } }
    }

    fun cookie(): String? = cookie(TabSections.plain(), footer())

    fun cookie(listed: List<String>, footer: String) = effect("Cookie Buff", listed, footer, cookie)?.let(SkyBlockTime::shorter)

    fun godPotion(): String? = effect("God Potion", TabSections.plain(), footer(), godPotion)?.let(SkyBlockTime::shorter)

    /** Like `17/26`. Hypixel never says the maximum, it depends on the island. */
    fun players(): String? {
        val lines = TabSections.plain()
        val listed = lines.firstNotNullOfOrNull { count.matchEntire(it)?.groupValues?.get(1) }
            ?: lines.filter { player.containsMatchIn(it) }.distinct().size.takeIf { it > 0 }?.toString() ?: return null
        val limit = if (value("Server")?.startsWith(MEGA) == true) 60 else limit(AreaRules.current)
        return if (limit == null) listed else "$listed/$limit"
    }

    private fun limit(area: Area?) = when (area) {
        null, Area.PRIVATE_ISLAND, Area.GARDEN -> null
        Area.KUUDRA, Area.MINESHAFT -> 4
        Area.DUNGEONS -> 5
        Area.DARK_AUCTION -> 12
        Area.BACKWATER_BAYOU -> 16
        Area.HUB -> 26
        Area.JERRYS_WORKSHOP -> 27
        else -> 24
    }
}
