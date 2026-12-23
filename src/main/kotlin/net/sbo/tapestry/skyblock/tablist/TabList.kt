package net.sbo.tapestry.skyblock.tablist

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.StylePart
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.mixin.TabOverlayAccessor
import net.sbo.tapestry.skyblock.ElementLook
import net.sbo.tapestry.skyblock.Looks
import net.sbo.tapestry.skyblock.ServerIcons
import net.sbo.tapestry.skyblock.ServerIcons.serverText
import net.sbo.tapestry.vanilla.LayerReplacement
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.playerHead
import net.sbo.weaveui.core.dsl.span
import net.sbo.weaveui.fabric.WeaveUIHud

/**
 * The custom tab list. People and every info widget become own cards in columns.
 * Closed it costs one key check per frame. Open it reads the entries at most once per tick after a packet and once per second,
 * because other mods can change names without one. The document is built again only when a line or the style changed.
 * It sits top centered like vanilla and shrinks on its own when it would not fit the screen.
 * The editor shows it only while it is selected or with Draw all, so it never covers the other elements.
 */
internal object TabList : LayerReplacement {
    const val CARDS = "cards"
    const val WIDGETS = "widgets"
    private const val WIDGET = "widget."
    private const val PANEL = "#0e0e10d1"
    private const val CARD_COLOR = "#ffffff0d"
    private const val OUTLINE = "#ffffff59"
    private const val SELF = "#7fc4d633"
    private const val DEFAULT_ROWS = 22
    private const val DEFAULT_HEAD = 8
    private const val DEFAULT_GAP = 5
    private const val DEFAULT_PER_ROW = 4
    private const val DEFAULT_LIMIT = 80

    /** The text color of skyblock.css for server text without a color. */
    private const val PLAIN = "#dbdee1ff"
    private const val TOP = 10f
    private const val MARGIN = 8f
    private const val MIN_FIT = 0.3f
    private const val RECHECK_TICKS = 20
    private const val OFF_SCREEN = 10_000f
    private const val MAX_SEEN = 80
    private val STYLES = listOf("tapestry:skyblock.css")

    val people = StylePart(TabContent.PLAYERS, "Players", linkedMapOf(
        StyleProp.DIRECTION to "vertical", StyleProp.TAB_PER_ROW to DEFAULT_PER_ROW.toString(), StyleProp.TAB_LIMIT to DEFAULT_LIMIT.toString(),
        StyleProp.TAB_SORT to "server", StyleProp.SELF_TOP to "true",
        StyleProp.TAB_HEADS to "true", StyleProp.ICON_SIZE to DEFAULT_HEAD.toString(), StyleProp.TAB_LEVEL to "true", StyleProp.SELF_COLOR to SELF, StyleProp.TITLE_COLOR to "", StyleProp.COLOR to "",
        StyleProp.FONT to Looks.FONT, StyleProp.SIZE to "8", StyleProp.SHADOW to "false"
    ), mapOf(StyleProp.ICON_SIZE to "Head size", StyleProp.COLOR to "Names"))

    override val parts = listOf(
        StylePart(Looks.FRAME, "Frame", linkedMapOf(
            StyleProp.DIRECTION to "vertical", StyleProp.TAB_PER_ROW to DEFAULT_PER_ROW.toString(), StyleProp.TAB_ROWS to DEFAULT_ROWS.toString(),
            StyleProp.PADDING to "6", StyleProp.GAP to DEFAULT_GAP.toString(),
            StyleProp.RADIUS to "6", StyleProp.BACKGROUND to PANEL, StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE
        ).withImage(), mapOf(StyleProp.DIRECTION to "Cards in a")),
        StylePart(CARDS, "Cards", linkedMapOf(
            StyleProp.MIN_WIDTH to "90", StyleProp.PADDING to "4", StyleProp.GAP to "1", StyleProp.RADIUS to "4",
            StyleProp.BACKGROUND to CARD_COLOR, StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE
        ).withImage(), mapOf(StyleProp.GAP to "Line spacing")),
        people,
        StylePart(Looks.SECTIONS, "Widgets", emptyMap()),
        StylePart(Looks.DISPLAY, "Display", linkedMapOf(
            StyleProp.SERVER_ICONS to ServerIcons.AUTO, StyleProp.TAB_HEADER to "false", StyleProp.TAB_FOOTER to "false", StyleProp.TAB_KEEP to "false"
        ))
    )

    private fun MutableMap<StyleProp, String>.withImage() = apply {
        this[StyleProp.IMAGE] = ""
        this[StyleProp.IMAGE_MODE] = "stretch"
        this[StyleProp.IMAGE_X] = StyleProp.CENTER.toString()
        this[StyleProp.IMAGE_Y] = StyleProp.CENTER.toString()
        this[StyleProp.SLICE] = StyleProp.DEFAULT_SLICE.toString()
        this[StyleProp.EDGE] = ""
        this[StyleProp.SLICE_FILL] = "true"
        this[StyleProp.SMOOTH] = "false"
    }

    /** The style part of one row of the Widgets list. */
    fun part(key: String) = if (key == TabContent.PLAYERS) people.key else WIDGET + key

    /** True for the style parts behind the Widgets tab. */
    fun isWidget(part: String) = part == WIDGETS || part.startsWith(WIDGET)

    /**
     * The style rows of one card. Null is All widgets. A widget without own values shows those of All widgets.
     * An unset color shows what the server sends, so the swatch matches the list.
     */
    fun widgetPart(key: String?, all: Map<String, String>): StylePart {
        fun color(prop: StyleProp) = serverColor(key, prop)
        if (key == TabContent.PLAYERS) return StylePart(people.key, people.title, LinkedHashMap(people.defaults).apply {
            this[StyleProp.TITLE_COLOR] = color(StyleProp.TITLE_COLOR)
            this[StyleProp.COLOR] = color(StyleProp.COLOR)
        }, mapOf(StyleProp.ICON_SIZE to "Head size", StyleProp.COLOR to "Names"))
        fun shared(prop: StyleProp, fallback: String) = prop to (all[prop.key].takeIf { key != null } ?: fallback)
        return StylePart(if (key == null) WIDGETS else WIDGET + key, if (key == null) "All widgets" else TabContent.title(key), linkedMapOf(
            shared(StyleProp.DIRECTION, "vertical"), shared(StyleProp.TAB_PER_ROW, DEFAULT_PER_ROW.toString()),
            shared(StyleProp.TITLE_COLOR, color(StyleProp.TITLE_COLOR)), shared(StyleProp.COLOR, color(StyleProp.COLOR)),
            shared(StyleProp.VALUE_COLOR, color(StyleProp.VALUE_COLOR)),
            shared(StyleProp.FONT, Looks.FONT), shared(StyleProp.SIZE, "8"), shared(StyleProp.SHADOW, "false"), shared(StyleProp.SPLIT_VALUES, "true")
        ))
    }

    /** The most common server color of the titles, texts or values of a card. A null [key] looks at every widget. */
    fun serverColor(key: String?, prop: StyleProp): String {
        ensureRead()
        val colors = ArrayList<Int?>()
        fun first(line: TabLine, from: Int, until: Int = line.raw.length) = line.cut(from, until).firstOrNull()?.let { colors += it.color }
        if (key == TabContent.PLAYERS) for (group in content.people) {
            if (prop == StyleProp.TITLE_COLOR) first(group.title, 0)
            else for (line in group.lines) line.raw.indexOf(TabContent.playerName(line)).let { first(line, it) }
        } else for (widget in content.widgets) if (key == null || widget.key == key) {
            val lines = if (prop == StyleProp.TITLE_COLOR) listOf(widget.title) else widget.lines.ifEmpty { listOf(widget.title) }
            for (line in lines) {
                val colon = colon(line)
                if (prop != StyleProp.VALUE_COLOR) first(line, 0, if (colon < 0) line.raw.length else colon) else if (colon >= 0) first(line, colon + 1)
            }
        }
        val best = colors.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: return PLAIN
        return "#%06xff".format(best)
    }

    private val look = ElementLook(parts)

    override var enabled = false
        private set

    /** True while the list shows in the game. */
    var open = false
        private set
    private var keyDown = false
    private var shown = false
    private var hud: WeaveUIHud? = null
    private var built = false
    private var dirty = true
    private var checkedAt = Int.MIN_VALUE
    private var lines: List<TabLine> = emptyList()
    private var header: Component? = null
    private var footer: Component? = null
    private var content = TabContent(emptyList(), emptyList())
    private var order: List<String> = emptyList()
    private var hidden: Set<String> = emptySet()

    /** Every widget seen since the start, so the editor also lists those of other islands. */
    private val seen = linkedSetOf(TabContent.PLAYERS)

    /** Drawn by the player list layer in place of vanilla. Allocated once. */
    val element = HudElement { ctx, _ -> draw(ctx) }

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customTabList = on)

    override fun configure(settings: EditorSettings) {
        enabled = settings.customTabList
        val restyled = look.update(settings.styles[VanillaHud.playerList.id].orEmpty())
        if (restyled || order != settings.tabOrder || hidden != settings.hiddenTabWidgets) {
            order = settings.tabOrder
            hidden = settings.hiddenTabWidgets
            built = false
        }
        if (!enabled) release()
    }

    override fun release() {
        hud?.unmount()
        hud = null
        built = false
        open = false
        keyDown = false
        lines = emptyList()
        dirty = true
    }

    /** The entries changed. They are read again on the next tick that shows the list. */
    fun invalidate() {
        dirty = true
    }

    /** The menu can open before the list was drawn once. */
    private fun ensureRead() {
        if (lines.isNotEmpty()) return
        ServerPalette.reload()
        if (read(Minecraft.getInstance(), true)) built = false
    }

    /** The keys of the Widgets list in their order: everything seen since the start and every hidden card. */
    fun rows(settings: EditorSettings): List<String> {
        ensureRead()
        return TabContent.ordered(settings.tabOrder, seen + settings.hiddenTabWidgets)
    }

    /** True while the list covers the game. A hidden list or one outside SkyBlock is not asked for its key anymore, so [open] alone may be old. */
    val showing get() = open && enabled && VanillaHud.inSkyBlock() && !VanillaHud.playerList.hidden

    /** True while the editor draws the list, see the class comment. */
    private fun previewed(editor: HudEditorScreen) =
        editor.selected === VanillaHud.playerList || editor.settings.showInactive && editor.settings.drawInactive

    private fun pressed(mc: Minecraft): Boolean {
        val down = mc.options.keyPlayerList.isDown
        if (look.value(Looks.DISPLAY, StyleProp.TAB_KEEP) != "true") open = down
        else if (down && !keyDown) open = !open
        keyDown = down
        return open
    }

    private fun draw(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        val editor = mc.gui.screen() as? HudEditorScreen
        val show = if (editor != null) previewed(editor) else pressed(mc)
        mc.gui.hud.tabList.setVisible(show && editor == null)
        if (!show) {
            shown = false
            return
        }
        if (!shown) {
            shown = true
            if (ServerPalette.reload()) dirty = true
        }
        val tick = mc.gui.hud.guiTicks
        if (!built || tick != checkedAt && (dirty || tick - checkedAt !in 0 until RECHECK_TICKS)) {
            checkedAt = tick
            if (read(mc, editor != null)) built = false
        }
        val document = hud ?: WeaveUIHud(STYLES).also { hud = it }
        if (!built) {
            built = true
            document.render { list(mc.user.name) }
            measure(document, ctx)
        }
        if (document.width <= 0f || document.height <= 0f) return
        val layer = VanillaHud.playerList
        val scale = layer.scale
        val fit = minOf(1f, (ctx.guiWidth() - MARGIN) / (document.width * scale), (ctx.guiHeight() - TOP - MARGIN) / (document.height * scale))
            .coerceAtLeast(MIN_FIT)
        ctx.nextStratum()
        val width = document.width * fit
        val height = document.height * fit
        var left = (ctx.guiWidth() / 2f - width / 2f).toInt().toFloat()
        var top = TOP
        if (editor == null) {
            left += inside(layer.screenX(left), width * scale, ctx.guiWidth()) / scale
            top += inside(layer.screenY(top), height * scale, ctx.guiHeight()) / scale
        }
        VanillaHud.cover(ctx, left, top, width, height)
        val pose = ctx.pose()
        pose.pushMatrix()
        pose.translate(left, top)
        pose.scale(1f / scale, 1f / scale)
        try {
            document.draw(ctx, 0f, 0f, fit * scale)
        } finally {
            pose.popMatrix()
        }
    }

    /** How far a box from [start] has to move to stay on the screen. A full lobby makes a moved list longer than it was in the editor. */
    private fun inside(start: Float, size: Float, screen: Int) = start.coerceAtMost(screen - size).coerceAtLeast(0f) - start

    /** Lays a new document out far off screen, so its first visible frame is already centered. The editor must not measure that. */
    private fun measure(document: WeaveUIHud, ctx: GuiGraphicsExtractor) {
        VanillaHud.unmeasured { document.draw(ctx, -OFF_SCREEN, -OFF_SCREEN) }
    }

    /** Reads the entries and both server texts. Returns true when anything differs. The editor adds an example when there are no widgets. */
    private fun read(mc: Minecraft, editing: Boolean): Boolean {
        if (mc.player == null) return false
        dirty = false
        val overlay = mc.gui.hud.tabList
        val access = overlay as TabOverlayAccessor
        var next = access.`tapestry$players`().map { TabLine.of(overlay.getNameForDisplay(it), it.profile) }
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

    private fun number(part: String, prop: StyleProp, fallback: Int) =
        look.value(part, prop)?.toIntOrNull()?.coerceIn(prop.min, prop.max) ?: fallback

    private fun horizontal(part: String) = look.value(part, StyleProp.DIRECTION) == "horizontal"

    /** A grid fills its rows from left to right and keeps the entries of all rows in line. */
    private fun grid(columns: Int, spacing: Int) = "display: grid; grid-template-columns: repeat($columns, auto); column-gap: 10px; row-gap: ${spacing}px;"

    private fun color(part: String, prop: StyleProp) = look.color(part, prop)?.let(StyleProp::rgba)

    /** One box of the list. [height] counts its lines, [wide] keeps it alone in its column. */
    private class Card(val key: String, val height: Int, val wide: Boolean, val draw: NodeBuilder.() -> Unit)

    private fun NodeBuilder.list(own: String) {
        val rows = number(Looks.FRAME, StyleProp.TAB_ROWS, DEFAULT_ROWS)
        val gap = number(Looks.FRAME, StyleProp.GAP, DEFAULT_GAP)
        val display = look.source[Looks.DISPLAY].orEmpty()
        val cards = cards(own, rows)
        div(className = "tab-list", style = look.css(Looks.FRAME), key = look.revision) {
            if (display[StyleProp.TAB_HEADER.key] == "true") server(header)
            if (cards.isEmpty()) div(className = "tab-line") { +"Every card is hidden" }
            if (horizontal(Looks.FRAME)) {
                val perRow = number(Looks.FRAME, StyleProp.TAB_PER_ROW, DEFAULT_PER_ROW)
                for (row in cards.chunked(perRow)) div(className = "tab-row", style = "gap: ${gap}px;") {
                    for (card in row) div(className = "tab-card", style = look.css(CARDS), key = card.key) { card.draw(this) }
                }
            } else div(className = "tab-columns", style = "gap: ${gap}px;") {
                val columns = TabLayout.balanced(cards.map { it.height }, cards.indices.filterTo(HashSet()) { cards[it].wide }, rows)
                for (column in columns) div(className = "tab-column", style = "gap: ${gap}px;") {
                    for (index in column) {
                        val card = cards[index]
                        div(className = "tab-card", style = look.css(CARDS), key = card.key) { card.draw(this) }
                    }
                }
            }
            if (display[StyleProp.TAB_FOOTER.key] == "true") server(footer)
        }
    }

    /** The header or footer of the server, line by line. */
    private fun NodeBuilder.server(text: Component?) {
        val line = TabLine.of(text ?: return)
        div(className = "tab-server") {
            var from = 0
            while (from <= line.raw.length) {
                val end = line.raw.indexOf('\n', from).let { if (it < 0) line.raw.length else it }
                val parts = line.cut(from, end)
                if (parts.isNotEmpty()) div(className = "tab-line") { runs(parts, null, icons(Looks.DISPLAY)) }
                from = end + 1
            }
        }
    }

    private fun cards(own: String, rows: Int): List<Card> {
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
     * The own row moves to the top after sorting. Everyone past the limit becomes one line with the count.
     * Lines about a player, like the ultimate in a dungeon, always stay below that player.
     */
    private fun people(group: TabPeople, own: String, rows: Int): Card {
        val part = people.key
        val style = look.source[part].orEmpty()
        val sorted = when (style[StyleProp.TAB_SORT.key]) {
            "level" -> group.members.sortedByDescending { TabContent.level(it[0]) }
            "name" -> group.members.sortedBy { TabContent.playerName(it[0]).lowercase() }
            else -> group.members
        }
        val (self, others) = if (style[StyleProp.SELF_TOP.key] == "false") emptyList<List<TabLine>>() to sorted
        else sorted.partition { TabContent.isSelf(it[0], own) }
        val limit = number(part, StyleProp.TAB_LIMIT, DEFAULT_LIMIT)
        val members = (self + others).take(limit)
        val shown = members.flatten()
        val more = group.total - members.size
        val perRow = if (horizontal(part)) number(part, StyleProp.TAB_PER_ROW, DEFAULT_PER_ROW).coerceAtMost(shown.size.coerceAtLeast(1)) else 0
        val chunks = if (perRow > 0) listOf(shown) else shown.chunked((rows - 1).coerceAtLeast(1))
        val length = if (perRow > 0) (shown.size + perRow - 1) / perRow else chunks.firstOrNull()?.size ?: 0
        val css = look.css(part)
        val icons = icons(part)
        val names = color(part, StyleProp.COLOR)
        val title = color(part, StyleProp.TITLE_COLOR)
        val head = number(part, StyleProp.ICON_SIZE, DEFAULT_HEAD)
        val heads = style[StyleProp.TAB_HEADS.key] != "false"
        val levels = style[StyleProp.TAB_LEVEL.key] != "false"
        val highlight = " background-color: " + (color(part, StyleProp.SELF_COLOR) ?: StyleProp.rgba(SELF)) + ";"
        val spacing = number(CARDS, StyleProp.GAP, 1)
        return Card("people-" + TabContent.key(group.title.text), 1 + length + minOf(more, 1), chunks.size > 1) {
            div(className = "tab-line tab-title", style = css) { div { runs(group.title.cut(0), title, icons) } }
            if (chunks.isNotEmpty()) div(className = "tab-columns", style = "gap: 8px;") {
                for (chunk in chunks) div(className = "tab-column", style = if (perRow > 0) grid(perRow, spacing) else "gap: ${spacing}px;") {
                    for (line in chunk) {
                        div(className = "tab-line tab-player", style = css + if (TabContent.isSelf(line, own)) highlight else "") {
                            if (heads && line.profile != null && TabContent.isPerson(line)) {
                                playerHead(line.profile, className = "tab-head", style = "width: ${head}px; height: ${head}px;")
                            }
                            div { runs(line.cut(if (levels) 0 else TabContent.levelEnd(line)), names, icons) }
                        }
                    }
                }
            }
            if (more > 0) div(className = "tab-line tab-more", style = css) { div { +"... $more more" } }
        }
    }

    private fun widget(widget: TabWidget): Card {
        val part = WIDGET + widget.key
        val css = look.css(WIDGETS) + look.css(part)
        val icons = icons(part, WIDGETS)
        val split = (look.value(part, StyleProp.SPLIT_VALUES) ?: look.value(WIDGETS, StyleProp.SPLIT_VALUES)) != "false"
        fun tint(prop: StyleProp) = color(part, prop) ?: color(WIDGETS, prop)
        val title = tint(StyleProp.TITLE_COLOR)
        val text = tint(StyleProp.COLOR)
        val value = tint(StyleProp.VALUE_COLOR)
        val beside = (look.value(part, StyleProp.DIRECTION) ?: look.value(WIDGETS, StyleProp.DIRECTION)) == "horizontal" && widget.lines.size > 1
        val wanted = number(part, StyleProp.TAB_PER_ROW, number(WIDGETS, StyleProp.TAB_PER_ROW, DEFAULT_PER_ROW))
        val perRow = if (beside) wanted.coerceAtMost(widget.lines.size) else 1
        return Card(widget.key, 1 + (widget.lines.size + perRow - 1) / perRow, false) {
            entry(widget.title, "tab-line tab-title", css, split, title, value, icons)
            if (beside) div(style = grid(perRow, number(CARDS, StyleProp.GAP, 1))) {
                for (line in widget.lines) entry(line, "tab-line", css, split, text, value, icons)
            } else for (line in widget.lines) entry(line, "tab-line", css, split, text, value, icons)
        }
    }

    /** Index of the colon between label and value, or -1. A time like `4:50` has none. */
    private fun colon(line: TabLine) =
        line.raw.indexOf(':').takeIf { it > 0 && (it == line.raw.lastIndex || line.raw[it + 1].isWhitespace()) } ?: -1

    /** With [split] the value of `Label: value` moves to the right edge and the colon goes away. Otherwise the line stays as sent. */
    private fun NodeBuilder.entry(line: TabLine, className: String, css: String, split: Boolean, label: String?, value: String?, icons: Icons) {
        val colon = colon(line)
        div(className = className, style = css) {
            if (colon < 0) {
                div { runs(line.cut(0), label, icons) }
                return@div
            }
            val right = line.cut(colon + 1)
            if (split) {
                div { runs(line.cut(0, colon), label, icons) }
                if (right.isNotEmpty()) div(className = "tab-value") { runs(right, value, icons) }
            } else div {
                runs(line.cut(0, colon + 1), label, icons)
                if (right.isNotEmpty()) {
                    +" "
                    runs(right, value, icons)
                }
            }
        }
    }

    /** The look of the icons in one part. [fallback] is a second part to ask, like All widgets. */
    private fun icons(part: String, fallback: String = part) = Icons(
        ServerIcons.smooth(look.value(Looks.DISPLAY, StyleProp.SERVER_ICONS), look.value(part, StyleProp.FONT) ?: look.value(fallback, StyleProp.FONT)),
        (look.value(part, StyleProp.SHADOW) ?: look.value(fallback, StyleProp.SHADOW)) == "true"
    )

    private class Icons(val smooth: Boolean, val shadow: Boolean)

    private fun NodeBuilder.runs(parts: List<TextPart>, override: String?, icons: Icons) {
        for (part in parts) {
            val css = part.css(override)
            if (css.isEmpty()) serverText(part.text, icons.smooth, icons.shadow)
            else span(style = css) { serverText(part.text, icons.smooth, icons.shadow) }
        }
    }

    private val example by lazy {
        listOf(
            "§b§lInfo", "§b§lArea: §7Hub", " Server: §8mini12A", " Gems: §a1,250", "",
            "§e§lProfile: §aApple", " SB Level: §b[120] 45/100 XP", " Bank: §61.2M", "",
            "§e§lPet:", " §7[Lvl 100] §6Griffin", "",
            "§e§lStats:", " Strength: §c850", " Crit Chance: §9100", " Magic Find: §b105"
        ).map { TabLine.of(Component.literal(it)) }
    }
}
