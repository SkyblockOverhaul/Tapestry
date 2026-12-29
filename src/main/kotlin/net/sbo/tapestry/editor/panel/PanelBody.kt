package net.sbo.tapestry.editor.panel

import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.EditorWindow
import net.sbo.tapestry.editor.iconButton
import net.sbo.tapestry.editor.stripButton
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

/** The content of the open panel. While Tapestry is off only the elements of the host are listed, without tabs and sources. */
internal fun NodeBuilder.panelBody(panel: EditorPanel) {
    val enabled = Tapestry.enabled
    val list = panel.screen.settings.elementList || !enabled
    val finder = panel.finder
    header(panel, enabled)
    if (enabled) div(className = "strip main-tabs") {
        stripButton("Features", !list, "Turn things on and off and change their look") { tab(panel, false) }
        stripButton("On screen", list, "Every element on your screen") { tab(panel, true) }
    }
    if (enabled) finder.box(key = finder.version)
    if (enabled && list && finder.search.isEmpty()) {
        sources(panel)
        contexts(panel)
    }
    if (!enabled || list && finder.search.isEmpty()) selection(panel, enabled)
    if (!enabled) finder.box(key = finder.version)
    elementList(panel, enabled, list)
    footer(panel, enabled)
    for (corner in listOf("nw", "ne", "sw", "se")) div(className = "corner $corner", title = "Drag to resize")
}

private fun NodeBuilder.header(panel: EditorPanel, enabled: Boolean) {
    val screen = panel.screen
    div(className = "strip header") {
        div(className = "brand", id = "grip", title = "Drag to move panel") {
            +if (enabled) "Tapestry" else "SBO HUD"
        }
        iconButton("undo", "Undo (Ctrl+Z)", disabled = !screen.canUndo) { screen.undo(false) }
        iconButton("redo", "Redo (Ctrl+Y)", disabled = !screen.canRedo) { screen.undo(true) }
        if (enabled) iconButton("settings", "Tapestry settings") { panel.toggle(EditorWindow.SETTINGS) }
        iconButton("collapse", "Collapse panel") { panel.collapse(true) }
        button(className = "primary", title = "Saves and closes the editor (Esc)", onClick = { screen.onClose() }) { +"Done" }
    }
}

private fun tab(panel: EditorPanel, elements: Boolean) {
    val screen = panel.screen
    panel.finder.clear()
    screen.configure(screen.settings.copy(elementList = elements))
}

private fun NodeBuilder.selection(panel: EditorPanel, enabled: Boolean) {
    val screen = panel.screen
    val current = screen.selected
    div(className = "strip info") {
        val readout = when {
            screen.blocked -> "Group blocked. Alt-drag to detach."
            screen.area.targets.size > 1 -> "${screen.area.targets.size} selected. Drag one to move all."
            current == null && screen.settings.showInactive -> "Select an inactive row to preview it"
            current == null && enabled -> "Click an element for settings"
            current == null -> "Select an element to edit"
            current.locked -> "Locked. Click the lock to move it."
            else -> "X ${panel.lastX}    Y ${panel.lastY}    Scale ${kotlin.math.round(panel.lastScale * 100f).toInt()}%"
        }
        span(className = "readout") { +readout }
        if (current != null && screen.grouped(current)) button(title = "Takes this element out of its group, so it moves alone", onClick = { screen.detach(current) }) { +"Detach" }
    }
}

private fun NodeBuilder.footer(panel: EditorPanel, enabled: Boolean) {
    val screen = panel.screen
    val prefs = screen.settings
    div(id = "panel-switches", className = "strip") {
        stripButton("G Grid", prefs.grid, "Shows a grid and moves elements along it (G)") { screen.configure(prefs.copy(grid = !prefs.grid)) }
        stripButton("S Snap", prefs.snap, "Elements stick to the edges of others and to the middle of the screen (S)") {
            screen.configure(prefs.copy(snap = !prefs.snap))
        }
        if (Tapestry.enabled) stripButton("L Link", prefs.link && prefs.snap, "Elements that snap together become a group and move together (L)", !prefs.snap) {
            screen.configure(prefs.copy(link = !prefs.link))
        }
        stripButton("B Blur", prefs.blur, "Blurs the world behind the editor (B)") { screen.configure(prefs.copy(blur = !prefs.blur)) }
        button(title = "Open editor help (H)", onClick = { panel.toggle(EditorWindow.HELP) }) { +"H Help" }
        if (!enabled) {
            val blocked = Tapestry.blocked
            button(className = "use-tapestry", title = blocked ?: "Switch to Tapestry and edit every HUD element here",
                disabled = blocked != null, onClick = { useTapestry(panel) }) { +"Use Tapestry" }
        }
    }
}

/** Leaves this editor first so the host saves its own positions. Tapestry then opens its editor when ready. */
private fun useTapestry(panel: EditorPanel) {
    panel.screen.onClose()
    Tapestry.switch(true, open = true)
}
