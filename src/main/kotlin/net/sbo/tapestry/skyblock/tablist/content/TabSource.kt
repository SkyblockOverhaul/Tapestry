package net.sbo.tapestry.skyblock.tablist.content

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.mixin.hud.TabOverlayAccessor

internal class TabSource {
    var dirty = true
    private var lines: List<TabLine> = emptyList()
    var header: Component? = null
        private set
    var footer: Component? = null
        private set

    var content = TabContent(emptyList(), emptyList())
        private set

    private val seen = linkedSetOf(TabContent.PLAYERS)
    val empty get() = lines.isEmpty()

    /** The vanilla call sorts every player, so this must not run per frame. Returns true when anything differs from the last time. */
    fun read(mc: Minecraft, editing: Boolean): Boolean {
        if (mc.player == null) return false
        dirty = false
        val overlay = mc.gui.hud.tabList
        val access = overlay as TabOverlayAccessor
        var next = access.`tapestry$players`().map { info ->
            TabLine.of(overlay.getNameForDisplay(info), info.profile, info.takeIf { Tapestry.host?.animatesTab(it) == true })
        }
        if (editing && next.none { it.indented }) next = next + example
        val nextHeader = access.`tapestry$header`()
        val nextFooter = access.`tapestry$footer`()
        if (next == lines && nextHeader == header && nextFooter == footer) return false
        lines = next
        header = nextHeader
        footer = nextFooter
        content = TabContent.parse(next)
        for (widget in content.widgets) {
            val titled = widget.lines.isNotEmpty() || ':' in widget.title.text || '(' in widget.title.text
            if (titled && seen.size < MAX_SEEN) seen += widget.key
        }
        return true
    }

    fun release() {
        lines = emptyList()
        dirty = true
    }

    fun keys(settings: EditorSettings) = TabContent.ordered(settings.tabOrder, seen + settings.hiddenTabWidgets)

    /** The most common color in a card, or in every widget for a null [key]. [prop] picks titles, values or, for anything else, names and labels. */
    fun serverColor(key: String?, prop: StyleProp): String {
        val colors = ArrayList<Int?>()
        fun first(line: TabLine, from: Int, until: Int = line.raw.length) = line.cut(from, until).firstOrNull()?.let { colors += it.color }
        if (key == TabContent.PLAYERS) for (group in content.people) {
            if (prop == StyleProp.TITLE_COLOR) first(group.title, 0)
            else for (line in group.lines) line.raw.indexOf(TabContent.playerName(line)).let { first(line, it) }
        } else for (widget in content.widgets) if (key == null || widget.key == key) {
            val lines = if (prop == StyleProp.TITLE_COLOR) listOf(widget.title) else widget.lines.ifEmpty { listOf(widget.title) }
            for (line in lines) {
                val colon = line.colon()
                if (prop != StyleProp.VALUE_COLOR) first(line, 0, if (colon < 0) line.raw.length else colon) else if (colon >= 0) first(line, colon + 1)
            }
        }
        val best = colors.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: return PLAIN
        return "#%06xff".format(best)
    }

    private val example by lazy {
        listOf(
            "§b§lInfo", "§b§lArea: §7Hub", " Server: §8mini12A", " Gems: §a1,250", "",
            "§e§lProfile: §aApple", " SB Level: §b[120] 45/100 XP", " Bank: §61.2M", "",
            "§e§lPet:", " §7[Lvl 100] §6Griffin", "",
            "§e§lStats:", " Strength: §c850", " Crit Chance: §9100", " Magic Find: §b105"
        ).map { TabLine.of(Component.literal(it)) }
    }

    private companion object {
        const val PLAIN = "#dbdee1ff"
        const val MAX_SEEN = 80
    }
}
