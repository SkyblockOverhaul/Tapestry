package net.sbo.tapestry.editor.menu.options

import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.menuIcon
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.scoreboard.EventKind
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.scoreboard.Sidebar
import net.sbo.tapestry.skyblock.scoreboard.source.BoardStore
import net.sbo.tapestry.skyblock.scoreboard.source.BoardTab
import net.sbo.tapestry.skyblock.scoreboard.transfer.CustomScoreboardImport
import net.sbo.tapestry.skyblock.tablist.content.TabContent
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

/** What the sections with more than one kind of content offer besides their look. */
internal fun NodeBuilder.boardContent(screen: HudEditorScreen, section: Section?) {
    when (section) {
        Section.EVENT -> events(screen)
        Section.STATS -> stats(screen)
        in Section.widgets -> widgets(screen, section?.widgetPlace.orEmpty())
        else -> Unit
    }
}

/** The order only counts once the user changed it, until then the events sort by what comes next. */
private fun NodeBuilder.events(screen: HudEditorScreen) {
    val prefs = screen.settings
    val tab = prefs.styles[Sidebar.ID]?.get(Section.EVENT.part)?.get(StyleProp.EVENT_TAB.key) == "true"
    val all = EventKind.ordered(prefs.eventOrder)
    val kinds = if (tab) all else all.filter { it !in EventKind.listed }
    fun move(from: Int, by: Int) {
        val next = kinds.map { it.name }.toMutableList()
        next.add(from + by, next.removeAt(from))
        screen.configure(screen.settings.copy(eventOrder = TabContent.reorder(all.map { it.name }, next)))
    }
    div(className = "event-list") {
        for ((i, kind) in kinds.withIndex()) {
            val hidden = kind.name in prefs.hiddenEvents
            div(className = "event-row" + if (hidden) " concealed" else "", key = kind.name) {
                span(className = "event-name") { +kind.title }
                button(className = "menu-icon", title = "Up", disabled = i == 0, onClick = { move(i, -1) }) { +"\u2191" }
                button(className = "menu-icon", title = "Down", disabled = i == kinds.lastIndex, onClick = { move(i, 1) }) { +"\u2193" }
                menuIcon(if (hidden) "eye-off" else "eye", if (hidden) "Show" else "Hide") {
                    val now = screen.settings.hiddenEvents
                    screen.configure(screen.settings.copy(hiddenEvents = if (hidden) now - kind.name else now + kind.name))
                }
            }
        }
    }
    if (prefs.eventOrder.isNotEmpty()) chip("Sort by time again", hint = "Forgets your order") { screen.configure(screen.settings.copy(eventOrder = emptyList())) }
}

/** The values stand in the order the user turns them on. */
private fun NodeBuilder.stats(screen: HudEditorScreen) {
    val chosen = screen.settings.boardStats.ifEmpty { Section.stats.map { it.name } }
    div(className = "board-chips") {
        for (section in Section.stats) chip(section.title, section.name in chosen, "Turn it off and on again to put it at the end", key = section.name) {
            val next = if (section.name in chosen) chosen - section.name else chosen + section.name
            if (next.isNotEmpty()) screen.configure(screen.settings.copy(boardStats = next))
        }
    }
}

/** @param place Tells the places of the tab widgets apart, see [Section.widgetPlace]. */
private fun NodeBuilder.widgets(screen: HudEditorScreen, place: String) {
    val all = screen.settings.boardWidgets
    val chosen = Section.widgetsAt(place, all)
    val known = (chosen + BoardTab.widgets().keys).distinct()
    if (known.isEmpty()) return div(className = "menu-hint") { +"Join SkyBlock to see the widgets of your tab list" }
    div(className = "board-chips") {
        for (key in known) chip(TabContent.title(key), key in chosen, "Shows this widget of the tab list", key = key) {
            screen.configure(screen.settings.copy(boardWidgets = if (key in chosen) all - (place + key) else all + (place + key)))
        }
    }
}

/** Asks once more, because the look and the options of the board are replaced. Then it names what could not come along. */
internal val boardImport = component<HudEditorScreen>("BoardImport") { screen ->
    var armed by useState(false)
    var told by useState<List<String>?>(null)
    if (!CustomScoreboardImport.present) return@component
    button(className = "menu-link", title = "Takes over the lines, options and look from the Custom Scoreboard mod. Its own settings stay as they are", onClick = {
        if (!armed) armed = true
        else {
            armed = false
            told = try {
                val result = CustomScoreboardImport.load(screen.settings)
                screen.replaceSettings(result.settings)
                BoardStore.adopt()
                SkyBlockHud.board?.let { board -> board.restore(board.snapshot().replace(HudContext.GAME, result.place)) }
                result.missing
            } catch (_: Exception) {
                listOf("The settings of Custom Scoreboard cannot be read")
            }
        }
    }) { +if (armed) "Replace this scoreboard?" else "Import from Custom Scoreboard mod" }
    told?.let { missing ->
        div(className = "image-hint") {
            +if (missing.isEmpty()) "Imported. Turn Custom Scoreboard off now, else both show." else "Imported. Turn Custom Scoreboard off now. Not possible here: " + missing.joinToString() + "."
        }
    }
}
