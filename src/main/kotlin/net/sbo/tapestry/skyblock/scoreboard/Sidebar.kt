package net.sbo.tapestry.skyblock.scoreboard

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.scores.DisplaySlot
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.HudOrder
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.skyblock.ServerIcons
import net.sbo.tapestry.skyblock.ServerIcons.serverText
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.style.IconStyle
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dsl.div

/**
 * The custom SkyBlock scoreboard. [SidebarReader] reads the server lines, [SidebarRows] decides what shows and this class builds it.
 * Packet changes are collected once per tick and the document is rebuilt only when visible lines change.
 * The All sections style applies to every line and a section style wins over it.
 */
internal class Sidebar {
    val element = WeaveUIElement("tapestry:scoreboard", "SkyBlock Scoreboard", HudLayout(Anchor.RIGHT, -150f, -80f), Looks.board)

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
    private var previous: List<Pair<Section, String>>? = null

    /** Inner width of the board without a coin gain. While one shows on a board that grows to the left the other lines keep it. */
    private var calmWidth = 0f
    private var gainShown = false

    fun configure(settings: EditorSettings) {
        if (element.look.update(settings.styles[element.id].orEmpty())) {
            live = SidebarRows.isLive(element.look)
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
        if (keys == settings.scoreOrder && hidden == settings.hiddenSections) return
        keys = settings.scoreOrder
        order = Section.ordered(keys)
        hidden = settings.hiddenSections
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
        element.clear()
        rebuild()
    }

    /** Runs once per tick. While [editing], a board without lines shows a sample. Without a [level] there is only that sample. A hidden board reads nothing. */
    fun refresh(level: ClientLevel?, editing: Boolean) {
        if (element.look.advance()) rebuild()
        if (!editing && (element.hidden || element.inactive)) {
            replacing = level?.scoreboard?.getDisplayObjective(DisplaySlot.SIDEBAR) != null
            dirty = true
            return
        }
        val everyTick = live || element.look.value(Looks.DISPLAY, StyleProp.EVERY_TICK) == "true"
        if (!dirty && !everyTick && preview == editing) return
        dirty = false
        preview = editing
        val board = level?.scoreboard
        val objective = board?.getDisplayObjective(DisplaySlot.SIDEBAR)
        replacing = objective != null || editing
        val separators = element.look.value(Looks.DISPLAY, StyleProp.SEPARATORS)
        val rows = when {
            board != null && objective != null -> SidebarReader.read(board, objective, separators, gains)
            editing -> SidebarReader.sample()
            else -> mutableMapOf()
        }
        if (level != null) addTabRows(rows)
        val visible = SidebarRows.of(rows, element.look, order, hidden, editing)
        if (visible == previous) return
        if (previous != null && !gainShown) (element.editorBox?.children?.firstOrNull() as? Element)?.let { calmWidth = it.getBoundingClientRect().width }
        previous = visible
        gainShown = gains && visible.any { gaining(it) }
        if (visible.isEmpty()) return element.clear()
        build(visible)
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
        val calm = if (gainShown && calmWidth > 0f && element.growsLeft) "align-self: flex-end; box-sizing: border-box; width: ${calmWidth}px; " else ""
        val shared = look.css(Looks.ROWS)
        val title = shared + "text-align: center;"
        element.update {
            div(className = "sidebar", style = look.css(Looks.FRAME) + if (fixed) "justify-content: flex-start;" else "", key = look.revision) {
                for ((i, row) in visible.withIndex()) {
                    val (section, text) = row
                    val middle = if (!fixed) "" else (if (i == 0) "margin-top: auto; " else "") + if (i == visible.lastIndex) "margin-bottom: auto; " else ""
                    if (text.isEmpty()) {
                        div(style = "height: 5px; flex-shrink: 0; $middle") {}
                        continue
                    }
                    val base = if (section == Section.TITLE) title else shared
                    val season = if (section == Section.DATE && look.value(section.part, StyleProp.COLORED_MONTH) == "true") {
                        LineFormat.season(text)
                    } else ""
                    fun own(prop: StyleProp) = look.value(section.part, prop) ?: look.value(Looks.ROWS, prop)
                    val smooth = ServerIcons.smooth(display[StyleProp.SERVER_ICONS.key], own(StyleProp.FONT))
                    div(className = section.name.lowercase(), style = middle + (if (gaining(row)) "" else calm) + base + look.css(section.part) + season) {
                        serverText(text, smooth, IconStyle.shades(own(StyleProp.SHADOW)), own(StyleProp.COLOR))
                    }
                }
            }
        }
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
        val display = element.look.source[Looks.DISPLAY] ?: return false
        return screen is ChatScreen && display[StyleProp.HIDE_CHAT.key] == "true" ||
            display[StyleProp.HIDE_TAB.key] == "true" && (mc.options.keyPlayerList.isDown || TabList.showing) ||
            display[StyleProp.HIDE_DEBUG.key] == "true" && mc.debugOverlay.showDebugScreen()
    }

    /** The mouse is in GUI pixels. Returns true when the board used the click. */
    fun handleClick(mouseX: Double, mouseY: Double, shift: Boolean): Boolean {
        if (!replacing || element.hidden || element.inactive || !element.present) return false
        return SidebarClicks.handle(element, previous ?: return false, mouseX, mouseY, shift)
    }
}
