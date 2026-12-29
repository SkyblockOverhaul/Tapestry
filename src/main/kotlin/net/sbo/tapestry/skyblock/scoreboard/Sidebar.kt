package net.sbo.tapestry.skyblock.scoreboard

import java.util.Locale
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.chat.Component
import net.minecraft.world.scores.DisplaySlot
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.StyleCss
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.HudOrder
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.skyblock.Election
import net.sbo.tapestry.skyblock.ServerIcons
import net.sbo.tapestry.skyblock.ServerIcons.serverText
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.pet.read.PetTexts
import net.sbo.tapestry.skyblock.scoreboard.source.BoardSources
import net.sbo.tapestry.skyblock.scoreboard.source.BoardStore
import net.sbo.tapestry.skyblock.scoreboard.source.ServerText
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.style.IconStyle
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

/**
 * The custom SkyBlock scoreboard. [SidebarReader] reads the server lines, [SidebarRows] decides what shows and this class builds it.
 * Packet changes are collected once per tick and the document is rebuilt only when visible lines change.
 * The All sections style applies to every line and a section style wins over it.
 */
internal class Sidebar {
    val element = WeaveUIElement(ID, "SkyBlock Scoreboard", HudLayout(Anchor.RIGHT, -150f, -80f), Looks.board)

    var replacing = false
        private set

    val outsideSkyBlock get() = element.look.value(Looks.DISPLAY, StyleProp.OUTSIDE_SKYBLOCK) == "true"
    var dirty = true
    private var preview = false
    private var keys = emptyList<String>()
    private var order = Section.entries.toList()
    private var hidden = emptySet<String>()
    private var enabledTab = emptySet<String>()
    private var gains = false
    private var live = false
    private var smooth = false
    private var profile = ""
    private var events = emptyList<String>()
    private var hiddenEvents = emptySet<String>()
    private var stats = emptyList<Section>()
    private var widgets = emptyList<String>()
    private val style = BoardStyle(element.look)
    private val changes = GainTracker(GameClock::now)
    private var nextPulse = 0L

    /** The sections that have to be filled from somewhere else. */
    private var wanted = emptySet<Section>()
    private val asks get() = BoardSources.asks(wanted, style)
    private var previous: List<Pair<Section, String>>? = null

    /** The texts of [previous] with their color codes, or the same without. */
    private var painted = emptyList<String>()
    private var shownStats = emptyList<Section>()
    private val colored get() = element.look.value(Looks.DISPLAY, StyleProp.SERVER_COLORS) == "true"

    /** Inner width of the board without a coin gain. While one shows on a board that grows to the left the other lines keep it. */
    private var calmWidth = 0f
    private var gainShown = false

    fun configure(settings: EditorSettings) {
        if (element.look.update(settings.styles[element.id].orEmpty())) {
            live = SidebarRows.isLive(element.look)
            smooth = style.on(Section.TIME, StyleProp.SMOOTH_TIME, false)
            rebuild()
        }
        if (gains != settings.showCoinGains) {
            gains = settings.showCoinGains
            rebuild()
        }
        val balances = Section.balances.filter { element.look.value(it.part, StyleProp.TAB_BALANCE) != "false" }
        val nextTab = if (balances.isEmpty()) settings.tabSections else settings.tabSections + balances.map { it.name }
        if (enabledTab != nextTab) {
            enabledTab = nextTab
            invalidateTab()
            rebuild()
        }
        if (events != settings.eventOrder || hiddenEvents != settings.hiddenEvents || widgets != settings.boardWidgets) {
            events = settings.eventOrder
            hiddenEvents = settings.hiddenEvents
            widgets = settings.boardWidgets
            rebuild()
        }
        stats = settings.boardStats.mapNotNull { key -> Section.stats.find { it.name == key } }.ifEmpty { Section.stats }
        wanted = Section.entries.filterTo(LinkedHashSet()) { it.optional && it.name in enabledTab }
        val off = settings.hiddenSections + Section.entries.filter { it.optional && it.name !in enabledTab }.map { it.name }
        if (keys == settings.scoreOrder && hidden == off) return
        keys = settings.scoreOrder
        order = Section.ordered(keys)
        hidden = off
        rebuild()
    }

    fun invalidateTab() {
        if (enabledTab.isNotEmpty()) dirty = true
    }

    private fun rebuild() {
        previous = null
        dirty = true
    }

    fun clear() {
        replacing = false
        changes.reset()
        element.clear()
        rebuild()
    }

    /** Runs once per tick. While [editing], a board without lines shows a sample. Without a [level] there is only that sample. A hidden board shows nothing and reads no lines. */
    fun refresh(level: ClientLevel?, editing: Boolean) {
        if (element.look.advance()) rebuild()
        if (!editing && (element.hidden || element.inactive)) {
            replacing = level?.scoreboard?.getDisplayObjective(DisplaySlot.SIDEBAR) != null
            dirty = true
            return
        }
        val skyBlock = VanillaHud.inSkyBlock()
        val outside = !editing && !skyBlock
        if (level != null && skyBlock) {
            if (asks) Election.refresh()
            followProfile()
        }
        val now = GameClock.now()
        if (BoardStore.dirty || changes.ended() || (wanted.isNotEmpty() || smooth) && now >= nextPulse) {
            BoardStore.dirty = false
            nextPulse = now + PULSE_MS
            dirty = true
        }
        val everyTick = live || element.look.value(Looks.DISPLAY, StyleProp.EVERY_TICK) == "true"
        if (!dirty && !everyTick && preview == editing) return
        dirty = false
        preview = editing
        val board = level?.scoreboard
        val objective = board?.getDisplayObjective(DisplaySlot.SIDEBAR)
        replacing = objective != null || editing
        val separators = element.look.value(Looks.DISPLAY, StyleProp.SEPARATORS)
        val texts = if (objective == null) emptyList() else SidebarLines.texts(board, objective)
        val lines = when {
            objective != null -> SidebarReader.read(objective.displayName, texts, separators, outside)
            editing -> SidebarReader.sample()
            else -> SidebarReader.Lines(mutableMapOf())
        }
        val rows = lines.rows
        if (!outside) {
            if (level != null) addTabRows(rows)
            kernels(rows)
            BoardSources.fill(rows, wanted, style, widgets, editing)
            arrange(lines)
        }
        val gained = if (gains && !outside) gained(rows) else emptyMap()
        val visible = SidebarRows.of(rows, element.look, order, if (outside) hidden - Section.OTHER.name else hidden, gained, editing, outside)
        val colors = painted(visible, texts + listOfNotNull(objective?.displayName))
        if (visible == previous && colors == painted) return
        painted = colors
        if (previous != null && !gainShown) (element.editorBox?.children?.firstOrNull() as? Element)?.let { calmWidth = it.getBoundingClientRect().width }
        previous = visible
        gainShown = gains && visible.any { gaining(it) }
        if (visible.isEmpty()) return element.clear()
        build(visible)
    }

    /** The server does not always send them. */
    private fun kernels(rows: MutableMap<Section, MutableList<String>>) {
        rows[Section.KERNELS]?.let { return BoardStore.kernels(it) }
        if (!style.on(Section.KERNELS, StyleProp.KEEP_VALUE, false)) return
        BoardStore.memory.kernels?.let { rows[Section.KERNELS] = mutableListOf("Kernels: " + "%,d".format(Locale.US, it)) }
    }

    private fun painted(visible: List<Pair<Section, String>>, server: List<Component>): List<String> {
        if (!colored) return visible.map { it.second }
        val own = ServerText.byPlain(server)
        val listed = TabSections.colored()
        val people = Election.result?.let { listOfNotNull(it.mayor, it.minister) }.orEmpty()
        val colors = LineColors({ own[it] ?: listed[it] }, style.on(Section.DATE, StyleProp.COLORED_MONTH, false), people)
        return visible.map { (section, text) -> colors.paint(section, text) }
    }

    /** The values of another SkyBlock profile are no gain. */
    private fun followProfile() {
        val next = BoardStore.profile
        if (profile == next) return
        if (profile.isNotEmpty()) changes.reset()
        profile = next
    }

    /** Orders the events and applies the options that need more than one line. Without an own order the blank lines of the server stay. */
    private fun arrange(lines: SidebarReader.Lines) {
        val rows = lines.rows
        val added = BoardSources.events(lines.events, style)
        val sorts = style.on(Section.EVENT, StyleProp.SORT_EVENTS, true)
        val plain = events.isEmpty() && hiddenEvents.isEmpty() && !added && !style.changes(Section.EVENT)
        if (!plain) {
            val shown = SectionLines.events(lines.events, style, events, hiddenEvents)
            if (shown.isEmpty()) rows.remove(Section.EVENT) else rows[Section.EVENT] = shown
        } else if (sorts) rows[Section.EVENT]?.takeIf { it.size > 1 }?.let { rows[Section.EVENT] = SidebarRows.sortedEvents(it) }
        SectionLines.bitsTotal(rows, style)
        if (Section.STATS in wanted) {
            val values = withSoulflow(rows)
            shownStats = SectionLines.shownStats(values, stats)
            rows[Section.STATS] = SectionLines.stats(values, stats, style.number(Section.STATS, StyleProp.STATS_ROW, STATS_PER_LINE))
        }
        SectionLines.apply(rows, style)
    }

    /** The values in one line can show it without its own section. */
    private fun withSoulflow(rows: Map<Section, List<String>>): Map<Section, List<String>> {
        if (Section.SOULFLOW !in stats || Section.SOULFLOW in rows) return rows
        return BoardSources.soulflow()?.let { rows + (Section.SOULFLOW to listOf(it)) } ?: rows
    }

    private fun gained(rows: Map<Section, List<String>>): Map<Section, String> {
        val result = HashMap<Section, String>()
        for (section in Section.gaining) {
            val text = rows[section]?.firstOrNull { ':' in it }?.substringAfter(':')?.trim() ?: continue
            val part = text.split('/').map { it.trim() }.firstOrNull { PetTexts.number(it) != null } ?: continue
            changes.follow(section, PetTexts.number(part) ?: continue, PetTexts.precision(part)).takeIf { it.isNotEmpty() }?.let { result[section] = it }
        }
        return result
    }

    private fun addTabRows(rows: MutableMap<Section, MutableList<String>>) {
        if (enabledTab.isNotEmpty()) {
            for ((section, lines) in TabSections.read()) {
                if (section == Section.BANK && lines.isNotEmpty()) {
                    BankTracker.fromTab(lines.first())
                    continue
                }
                if (section.name in enabledTab && section !in rows) rows[section] = lines.toMutableList()
            }
        }
        if (Section.BANK !in rows && element.look.value(Section.BANK.part, StyleProp.TAB_BALANCE) != "false") {
            BankTracker.line()?.let { rows[Section.BANK] = mutableListOf(it) }
        }
    }

    /** A fixed height centers its content with automatic margins. They are zero when more lines than fit are there, so the title stays and the end is cut. */
    private fun build(visible: List<Pair<Section, String>>) {
        val look = element.look
        val fixed = look.value(Looks.FRAME, StyleProp.FRAME_HEIGHT)?.toIntOrNull() != null
        val display = look.source[Looks.DISPLAY].orEmpty()
        val calm = if (gainShown && calmWidth > 0f && element.growsLeft) "align-self: flex-end; box-sizing: border-box; min-width: ${calmWidth}px; " else ""
        val image = StyleCss.imageLayer(look.source[Looks.FRAME])
        val shared = look.css(Looks.ROWS)
        val title = shared + "text-align: center;"
        val blank = if (colored) (look.length(Looks.ROWS, StyleProp.SIZE) ?: DEFAULT_SIZE) + FULL_LINE else BLANK
        var stat = 0
        element.update {
            div(className = if (image == null) "sidebar" else "sidebar layered", style = look.css(Looks.FRAME) + if (fixed) "justify-content: flex-start;" else "", key = look.revision) {
                for ((i, row) in visible.withIndex()) {
                    val section = row.first
                    val text = painted[i]
                    val middle = if (!fixed) "" else (if (i == 0) "margin-top: auto; " else "") + if (i == visible.lastIndex) "margin-bottom: auto; " else ""
                    if (text.isEmpty()) {
                        div(style = "height: ${blank}px; flex-shrink: 0; $middle") {}
                        continue
                    }
                    val base = if (section == Section.TITLE) title else shared
                    val season = if (section == Section.DATE && look.value(section.part, StyleProp.COLORED_MONTH) == "true") {
                        LineFormat.season(text, colored)
                    } else ""
                    fun own(prop: StyleProp) = look.value(section.part, prop) ?: look.value(Looks.ROWS, prop)
                    val smooth = ServerIcons.smooth(display[StyleProp.SERVER_ICONS.key], own(StyleProp.FONT))
                    val indent = if (style.on(section, StyleProp.INDENT, false)) "padding-left: ${INDENT}px; " else ""
                    div(className = section.name.lowercase(), style = middle + indent + (if (gaining(row)) "" else calm) + base + look.css(section.part) + season) {
                        val shadow = IconStyle.shades(own(StyleProp.SHADOW))
                        val label = LabelText.of(section, text, own(StyleProp.BOARD_LABEL))
                        val tint = own(StyleProp.LABEL_COLOR)?.ifEmpty { null }
                        if (section == Section.STATS && style.on(section, StyleProp.STATS_COLORS, true)) {
                            for ((n, value) in text.split(SectionLines.BETWEEN).withIndex()) {
                                if (n > 0) serverText(SectionLines.BETWEEN, smooth, shadow, own(StyleProp.COLOR))
                                val color = lineColor(shownStats.getOrNull(stat++))
                                span(style = "color: ${StyleProp.rgba(color)};") { serverText(value, smooth, shadow, color) }
                            }
                        } else if (label == null || tint == null && !label.moved) serverText(text, smooth, shadow, own(StyleProp.COLOR))
                        else for ((part, isLabel) in label.parts) {
                            val color = if (isLabel) tint else null
                            if (color != null) span(style = "color: ${StyleProp.rgba(color)};") { serverText(part, smooth, shadow, color) }
                            else serverText(part, smooth, shadow, own(StyleProp.COLOR))
                        }
                    }
                }
                if (image != null) div(className = "board-image", style = image) {}
            }
        }
    }

    /** The color the value would have in a line of its own. */
    private fun lineColor(section: Section?) = element.look.color((section ?: Section.STATS).part, StyleProp.COLOR)
        ?: element.look.color(Looks.ROWS, StyleProp.COLOR) ?: (section ?: Section.STATS).color

    companion object {
        /** Saved layouts and styles go by it. */
        const val ID = "tapestry:scoreboard"
        private const val PULSE_MS = 500L
        private const val STATS_PER_LINE = 3
        private const val INDENT = 5
        private const val BLANK = 5

        /** Makes a blank row as high as one with text. The stylesheet takes 2 pixels off again. */
        private const val FULL_LINE = 3
        private const val DEFAULT_SIZE = 9
    }

    private fun gaining(row: Pair<Section, String>) = row.first in Section.gaining && LineFormat.hasGain(row.second)

    fun draw(ctx: GuiGraphicsExtractor, mc: Minecraft) {
        val screen = mc.gui.screen()
        if (screen !is HudEditorScreen && concealed(mc, screen)) return
        val window = mc.window
        element.resolve(HudContext.of(screen), window.guiScaledWidth, window.guiScaledHeight)
        HudOrder.show(ctx, element)
    }

    private fun concealed(mc: Minecraft, screen: Screen?): Boolean {
        if (SkyBlockHud.boardOff) return true
        val display = element.look.source[Looks.DISPLAY] ?: return false
        return screen is ChatScreen && display[StyleProp.HIDE_CHAT.key] == "true" ||
            display[StyleProp.HIDE_TAB.key] == "true" && (mc.options.keyPlayerList.isDown || TabList.showing) ||
            display[StyleProp.HIDE_DEBUG.key] == "true" && mc.debugOverlay.showDebugScreen()
    }

    /** The line under the mouse in the open chat, or null. */
    fun hovered(mouseX: Double, mouseY: Double): Pair<Section, String>? {
        if (!replacing || SkyBlockHud.boardOff || element.hidden || element.inactive || !element.present) return null
        return SidebarClicks.rowAt(element, previous ?: return null, mouseX, mouseY)
    }

    /** The mouse is in GUI pixels. Returns true when the board used the click. */
    fun handleClick(mouseX: Double, mouseY: Double, shift: Boolean): Boolean {
        if (!replacing || SkyBlockHud.boardOff || element.hidden || element.inactive || !element.present) return false
        return SidebarClicks.handle(element, previous ?: return false, mouseX, mouseY, shift)
    }
}
