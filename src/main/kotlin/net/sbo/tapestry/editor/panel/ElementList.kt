package net.sbo.tapestry.editor.panel

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.features.SettingSearch
import net.sbo.tapestry.editor.features.featureList
import net.sbo.tapestry.editor.features.heading
import net.sbo.tapestry.editor.iconButton
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.scroll
import net.sbo.weaveui.core.dsl.span

/** The scrolling part of the panel with the features or the elements on screen. A search goes through both and also through the single settings. */
internal fun NodeBuilder.elementList(panel: EditorPanel, enabled: Boolean, list: Boolean) {
    val screen = panel.screen
    val prefs = screen.settings
    val rows = panel.rows
    val search = panel.finder.search
    val showInactive = prefs.showInactive
    scroll(className = "elements weaveui-autohide", id = "elements", key = if (search.isNotEmpty()) "found" else if (list) "elements" else "features") {
        val searching = search.isNotEmpty()
        var count = if (enabled && (!list || searching)) featureList(screen, panel, search) else 0
        if (!list && !searching && enabled) return@scroll
        if (searching && enabled && rows.any { screen.active(it) && it.label.contains(search, ignoreCase = true) }) heading("On screen")
        for (target in rows) {
            if (!screen.active(target) || !target.label.contains(search, ignoreCase = true)) continue
            val inactive = screen.inactive(target)
            if (!showInactive && !searching && inactive) continue
            entry(panel, target, enabled, inactive)
            count++
        }
        if (searching && enabled) {
            val found = SettingSearch.find(screen, search)
            with(SettingSearch) { results(panel, found) }
            count += found.size
        }
        if (count == 0) div(className = "note") {
            +if (searching) "Nothing found." else if (!prefs.sbo && !prefs.vanilla) "Select a source to edit." else "No elements."
        }
    }
}

private fun NodeBuilder.entry(panel: EditorPanel, target: EditorTarget, enabled: Boolean, inactive: Boolean) {
    val screen = panel.screen
    val selected = screen.selected === target || target in screen.area.targets
    val state = if (selected) " selected" else ""
    val status = if (inactive) " missing" else if (target.hidden) " hidden-row" else ""
    div(className = "row$state$status", key = target.editorId, id = target.editorId,
        onContextMenu = { if (enabled) panel.options(target, it.clientX.toInt(), it.clientY.toInt()) }) {
        val name = if (screen.grouped(target)) "+ ${target.label}" else target.label
        button(className = "name", title = if (inactive) "Select to preview ${target.label}" else target.label,
            onClick = { screen.select(target) }) { +name }
        if (inactive) span(className = "badge") { +"Inactive" }
        else if (enabled && screen.ownIn(target, screen.settings.context)) {
            span(className = "badge own", title = "Own position in " + contextName(screen.settings.context)) { +"Own" }
        }
        if (enabled) {
            if (target.hideable) {
                if (target.hidden) iconButton("eye-off", "Show ${target.label}", "marked") { toggleVisibility(panel, target) }
                else iconButton("eye", "Hide ${target.label}") { toggleVisibility(panel, target) }
            }
            if (target.locked) iconButton("lock", "Unlock ${target.label}", "marked") { screen.lock(target) }
            else iconButton("unlock", "Lock ${target.label}") { screen.lock(target) }
        }
        iconButton("reset", "Reset ${target.label}") { screen.reset(target) }
    }
}

/** The row stays under the mouse even when the element moves to another place in the list. */
private fun toggleVisibility(panel: EditorPanel, target: EditorTarget) {
    panel.listScroll.hold(target)
    panel.screen.hide(target)
}
