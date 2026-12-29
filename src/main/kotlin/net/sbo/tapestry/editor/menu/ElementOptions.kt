package net.sbo.tapestry.editor.menu

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.menu.options.actionBar
import net.sbo.tapestry.editor.menu.options.areaOptions
import net.sbo.tapestry.editor.menu.options.boardImport
import net.sbo.tapestry.editor.menu.options.chatWidth
import net.sbo.tapestry.editor.menu.options.disableLinks
import net.sbo.tapestry.editor.menu.options.formats
import net.sbo.tapestry.editor.menu.options.offer
import net.sbo.tapestry.editor.menu.options.sections
import net.sbo.tapestry.editor.menu.options.tabWidgets
import net.sbo.tapestry.editor.menu.options.vanillaLink
import net.sbo.tapestry.editor.menu.style.copyStyle
import net.sbo.tapestry.editor.menu.style.customize
import net.sbo.tapestry.editor.menu.style.tabs
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.element.free.FreeLayers
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.statbars.stat.Stat
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.skyblock.tablist.content.TabContent
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.VanillaLayer
import net.sbo.tapestry.vanilla.chat.input.ChatInputPlace
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div

/**
 * The menu of one element with one tab per style part. Every action keeps it open. Only the close button, Escape, a click outside or
 * switching to vanilla closes it.
 */
internal fun NodeBuilder.elementOptions(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    val menu = panel.menu
    val open: (EditorTarget?) -> Unit = { panel.options(it) }
    val board = target === SkyBlockHud.board
    val stat = SkyBlockHud.statFor(target)
    val parts = target.styleParts
    val chosen = (parts.firstOrNull { it.key == menu.part } ?: parts.firstOrNull())?.let {
        if (it === TabList.people) TabList.widgetPart(TabContent.PLAYERS, emptyMap()) else it
    }
    val size = if (chosen != null) " customize-options" else if (board) " board-options" else ""
    div(id = "element-options", className = "options-window$size", style = menu.style, key = target.editorId, ref = menu.node) {
        div(className = "menu-header") {
            div(id = "options-grip", className = "menu-title", title = "Drag to move") { +target.label }
            if (stat != null && !menu.copying) {
                fun step(direction: Int) {
                    val count = Stat.entries.size
                    var index = (stat.ordinal + count + direction) % count
                    if (SkyBlockHud.stats[index] === SkyBlockHud.mergedOverflow) index = (index + count + direction) % count
                    open(SkyBlockHud.stats[index])
                }
                button(className = "menu-icon", title = "Previous stat", onClick = { step(-1) }) { +"<" }
                button(className = "menu-icon", title = "Next stat", onClick = { step(1) }) { +">" }
            }
            if (chosen != null && !menu.copying) {
                val simple = screen.settings.simple
                button(className = "menu-simple" + if (simple) " on" else "",
                    title = if (simple) "Show every setting" else "Show only the most important settings",
                    onClick = { screen.configure(screen.settings.copy(simple = !screen.settings.simple)) }) { +"Simple" }
            }
            button(className = "menu-icon", title = "Close (Esc)", onClick = {
                if (menu.copying) {
                    menu.copying(screen, false)
                    panel.changed()
                } else open(null)
            }) { +"x" }
        }
        if (menu.copying) {
            copyStyle(screen, target, panel)
            return@div
        }
        tools(screen, target, panel)
        if (target !== ChatInputPlace) areaOptions(screen, target, panel)
        if (screen.menu.areasOf == target.editorId) return@div
        if (target === VanillaHud.actionBar) actionBar(screen, open)
        if (chosen == null) {
            offer(screen, target, open)
            placement(screen, target)
            return@div
        }
        tabs(screen, target, panel, chosen.key)
        when (chosen.key) {
            Looks.SECTIONS -> if (target === VanillaHud.playerList) tabWidgets(screen, target, panel) else sections(screen, target, panel)
            Looks.FRAME -> {
                val shows = target is WeaveUIElement && !board && SkyBlockHud.reading(target) != null
                if (shows || placed(screen, target)) div(className = "menu-options") {
                    placement(screen, target)
                    if (shows) formats(screen, target, stat)
                }
                if (target === VanillaHud.chat) chatWidth(screen)
                customize(screen, target, chosen) { disableLinks(screen, target, panel, open) }
            }
            else -> {
                if (board && chosen.key == Looks.DISPLAY) boardImport(screen)
                val custom = (target as? VanillaLayer)?.replacement
                if (custom != null && placed(screen, target)) div(className = "menu-options") { placement(screen, target) }
                customize(screen, target, chosen) {
                    if (FreeLayers.kindOf(target) != null || target === SpotifyHud.element) disableLinks(screen, target, panel, open)
                    else if (custom != null && target !== VanillaHud.actionBar) vanillaLink(screen, target, custom, open)
                }
            }
        }
    }
}
