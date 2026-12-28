package net.sbo.tapestry.skyblock.tablist.view

import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.ServerIcons
import net.sbo.tapestry.skyblock.tablist.TabListStyle
import net.sbo.tapestry.skyblock.tablist.content.TabContent
import net.sbo.tapestry.skyblock.tablist.content.TabLine
import net.sbo.tapestry.skyblock.tablist.content.TabPeople
import net.sbo.tapestry.skyblock.tablist.content.TabSource
import net.sbo.tapestry.skyblock.tablist.content.TabWidget
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.IconStyle
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.playerHead

/** Builds the document of the custom tab list, a card per group of people and per widget. Runs only when the entries or the style changed. */
internal class TabView(private val look: ElementLook, private val source: TabSource, private val overlay: TabOverlay) {
    private var order: List<String> = emptyList()
    private var hidden: Set<String> = emptySet()

    fun arrange(order: List<String>, hidden: Set<String>): Boolean {
        if (this.order == order && this.hidden == hidden) return false
        this.order = order
        this.hidden = hidden
        return true
    }

    /** One box of the list. [height] counts its lines of [line] GUI pixels, [wide] keeps it alone in its column. */
    private class Card(val key: String, val height: Int, val wide: Boolean, val line: Double, val draw: NodeBuilder.() -> Unit)

    fun NodeBuilder.list(own: String) {
        val rows = number(Looks.FRAME, StyleProp.TAB_ROWS, TabListStyle.DEFAULT_ROWS)
        val gap = number(Looks.FRAME, StyleProp.GAP, TabListStyle.DEFAULT_GAP)
        val display = look.source[Looks.DISPLAY].orEmpty()
        val cards = cards(own, rows)
        fun NodeBuilder.card(card: Card) = div(className = "tab-card", style = look.css(TabListStyle.CARDS), key = card.key) { card.draw(this) }
        div(className = "tab-list", style = look.css(Looks.FRAME), key = look.revision) {
            if (display[StyleProp.TAB_HEADER.key] == "true") server(source.header)
            if (cards.isEmpty()) div(className = "tab-line") { +"Every card is hidden" }
            if (horizontal(Looks.FRAME)) {
                val perRow = number(Looks.FRAME, StyleProp.TAB_PER_ROW, TabListStyle.DEFAULT_PER_ROW)
                for (row in cards.chunked(perRow)) div(className = "tab-row", style = "gap: ${gap}px;") {
                    for (card in row) card(card)
                }
            } else div(className = "tab-columns", style = "gap: ${gap}px;") {
                val columns = TabLayout.balanced(cards.map { it.height }, cards.indices.filterTo(HashSet()) { cards[it].wide }, rows)
                val heights = columns.map { column -> column.sumOf { cards[it].pixels() } + gap * (column.size - 1) }
                val tallest = heights.maxOrNull() ?: 0.0
                for ((i, column) in columns.withIndex()) {
                    val fill = TabLayout.fill((tallest - heights[i]).toFloat(), column.size)
                    div(className = "tab-column tab-" + fill.name.lowercase(), style = "gap: ${gap}px;") {
                        for (index in column) card(cards[index])
                    }
                }
            }
            if (display[StyleProp.TAB_FOOTER.key] == "true") server(source.footer)
        }
    }

    /** About the drawn height. It only decides how a column fills up, the layout itself does the exact part. */
    private fun Card.pixels(): Double {
        val padding = number(TabListStyle.CARDS, StyleProp.PADDING, 4) + number(TabListStyle.CARDS, StyleProp.BORDER_WIDTH, 0)
        val spacing = number(TabListStyle.CARDS, StyleProp.GAP, 1)
        return height * line + (height - 1) * spacing + 2 * padding
    }

    private fun line(size: Int) = size * LINE

    private fun NodeBuilder.server(text: Component?) {
        val line = TabLine.of(text ?: return)
        div(className = "tab-server") {
            var from = 0
            while (from <= line.raw.length) {
                val end = line.raw.indexOf('\n', from).let { if (it < 0) line.raw.length else it }
                val parts = line.cut(from, end)
                if (parts.isNotEmpty()) div(className = "tab-line") { runs(parts, null, icons(Looks.DISPLAY), overlay) }
                from = end + 1
            }
        }
    }

    private fun cards(own: String, rows: Int): List<Card> {
        val content = source.content
        val widgets = content.widgets.associateBy { it.key }
        val cards = ArrayList<Card>()
        for (key in TabContent.ordered(order, listOf(TabContent.PLAYERS) + widgets.keys)) when (key) {
            in hidden -> Unit
            TabContent.PLAYERS -> content.people.mapTo(cards) { people(it, own, rows) }
            else -> cards += widget(widgets.getValue(key))
        }
        return cards
    }

    /**
     * More people than one column holds continue in the next column of the same card.
     * Lines about a player, like the ultimate in a dungeon, always stay below that player.
     */
    private fun people(group: TabPeople, own: String, rows: Int): Card {
        val part = TabListStyle.people.key
        val style = look.source[part].orEmpty()
        val sorted = when (style[StyleProp.TAB_SORT.key]) {
            "level" -> group.members.sortedByDescending { TabContent.level(it[0]) }
            "name" -> group.members.sortedBy { TabContent.playerName(it[0]).lowercase() }
            else -> group.members
        }
        val (self, others) = if (style[StyleProp.SELF_TOP.key] == "false") emptyList<List<TabLine>>() to sorted
        else sorted.partition { TabContent.isSelf(it[0], own) }
        val limit = number(part, StyleProp.TAB_LIMIT, TabListStyle.DEFAULT_LIMIT)
        val members = if (limit < TabListStyle.DEFAULT_LIMIT) (self + others).take(limit) else self + others
        val shown = members.flatten()
        val more = group.total - members.size
        val perRow = if (horizontal(part)) number(part, StyleProp.TAB_PER_ROW, TabListStyle.DEFAULT_PER_ROW).coerceAtMost(shown.size.coerceAtLeast(1)) else 0
        val chunks = if (perRow > 0) listOf(shown) else chunks(members, (rows - 1).coerceAtLeast(1))
        val length = if (perRow > 0) (shown.size + perRow - 1) / perRow else chunks.maxOfOrNull { it.size } ?: 0
        val css = look.css(part)
        val icons = icons(part)
        val names = color(part, StyleProp.COLOR)
        val title = color(part, StyleProp.TITLE_COLOR)
        val head = number(part, StyleProp.ICON_SIZE, TabListStyle.DEFAULT_HEAD)
        val heads = style[StyleProp.TAB_HEADS.key] != "false"
        val levels = style[StyleProp.TAB_LEVEL.key] != "false"
        val highlight = " background-color: " + (color(part, StyleProp.SELF_COLOR) ?: StyleProp.rgba(TabListStyle.SELF)) + ";"
        val spacing = number(TabListStyle.CARDS, StyleProp.GAP, 1)
        return Card("people-" + TabContent.key(group.title.text), 1 + length + minOf(more, 1), chunks.size > 1,
            maxOf(line(number(part, StyleProp.SIZE, SIZE)), if (heads) head.toDouble() else 0.0)) {
            div(className = "tab-line tab-title", style = css) { div { runs(group.title.cut(0), title, icons, overlay) } }
            if (chunks.isNotEmpty()) div(className = "tab-columns", style = "gap: 8px;") {
                for (chunk in chunks) div(className = "tab-column", style = if (perRow > 0) grid(perRow, spacing) else "gap: ${spacing}px;") {
                    for (line in chunk) {
                        div(className = "tab-line tab-player", style = css + if (TabContent.isSelf(line, own)) highlight else "") {
                            if (heads && line.profile != null && TabContent.isPerson(line)) {
                                playerHead(line.profile, className = "tab-head", style = "width: ${head}px; height: ${head}px;")
                            }
                            val node = Ref<Element?>(null)
                            if (line.moving != null) overlay.addMoving(line, node, css, names, icons, levels)
                            div(style = if (line.moving != null) "visibility: hidden;" else null, ref = node) {
                                runs(line.cut(if (levels) 0 else TabContent.levelEnd(line)), names, icons, overlay)
                            }
                        }
                    }
                }
            }
            if (more > 0) div(className = "tab-line tab-more", style = css) { div { +"... $more more" } }
        }
    }

    /** A value the widget does not set comes from All widgets. */
    private fun widget(widget: TabWidget): Card {
        val part = TabListStyle.part(widget.key)
        val css = look.css(TabListStyle.WIDGETS) + look.css(part)
        val icons = icons(part, TabListStyle.WIDGETS)
        val split = look.value(part, StyleProp.SPLIT_VALUES) ?: look.value(TabListStyle.WIDGETS, StyleProp.SPLIT_VALUES) != "false"
        fun tint(prop: StyleProp) = color(part, prop) ?: color(TabListStyle.WIDGETS, prop)
        val title = tint(StyleProp.TITLE_COLOR)
        val text = tint(StyleProp.COLOR)
        val value = tint(StyleProp.VALUE_COLOR)
        val beside = look.value(part, StyleProp.DIRECTION) ?: look.value(TabListStyle.WIDGETS, StyleProp.DIRECTION) == "horizontal" && widget.lines.size > 1
        val wanted = number(part, StyleProp.TAB_PER_ROW, number(TabListStyle.WIDGETS, StyleProp.TAB_PER_ROW, TabListStyle.DEFAULT_PER_ROW))
        val perRow = if (beside) wanted.coerceAtMost(widget.lines.size) else 1
        return Card(widget.key, 1 + (widget.lines.size + perRow - 1) / perRow, false,
            line(number(part, StyleProp.SIZE, number(TabListStyle.WIDGETS, StyleProp.SIZE, SIZE)))) {
            entry(widget.title, "tab-line tab-title", css, split, title, value, icons)
            if (beside) div(style = grid(perRow, number(TabListStyle.CARDS, StyleProp.GAP, 1))) {
                for (line in widget.lines) entry(line, "tab-line", css, split, text, value, icons)
            } else for (line in widget.lines) entry(line, "tab-line", css, split, text, value, icons)
        }
    }

    /** [split] moves the value of `Label: value` to the right edge and drops the colon. Null colors keep those of the server. */
    private fun NodeBuilder.entry(line: TabLine, className: String, css: String, split: Boolean, label: String?, value: String?, icons: TabIcons) {
        val colon = line.colon()
        div(className = className, style = css) {
            if (colon < 0) {
                div { runs(line.cut(0), label, icons, overlay) }
                return@div
            }
            val right = line.cut(colon + 1)
            if (split) {
                div { runs(line.cut(0, colon), label, icons, overlay) }
                if (right.isNotEmpty()) div(className = "tab-value") { runs(right, value, icons, overlay) }
            } else div {
                runs(line.cut(0, colon + 1), label, icons, overlay)
                if (right.isNotEmpty()) {
                    +" "
                    runs(right, value, icons, overlay)
                }
            }
        }
    }

    private fun icons(part: String, fallback: String = part) = TabIcons(
        ServerIcons.smooth(look.value(Looks.DISPLAY, StyleProp.SERVER_ICONS), look.value(part, StyleProp.FONT) ?: look.value(fallback, StyleProp.FONT)),
        IconStyle.shades(look.value(part, StyleProp.SHADOW) ?: look.value(fallback, StyleProp.SHADOW))
    )

    private fun number(part: String, prop: StyleProp, fallback: Int) = look.length(part, prop) ?: fallback

    private fun color(part: String, prop: StyleProp) = look.color(part, prop)?.let(StyleProp::rgba)

    private fun horizontal(part: String) = look.value(part, StyleProp.DIRECTION) == "horizontal"

    private fun grid(columns: Int, spacing: Int) = "display: grid; grid-template-columns: repeat($columns, auto); column-gap: 10px; row-gap: ${spacing}px;"

    private companion object {
        const val LINE = 1.2125
        const val SIZE = 8

        /** Cuts a long group into columns of at most [rows] lines. The lines of one member never get separated. */
        fun chunks(members: List<List<TabLine>>, rows: Int): List<List<TabLine>> {
            val result = ArrayList<MutableList<TabLine>>()
            for (member in members) {
                if (result.isEmpty() || result.last().size + member.size > rows) result += ArrayList<TabLine>()
                result.last() += member
            }
            return result
        }
    }
}
