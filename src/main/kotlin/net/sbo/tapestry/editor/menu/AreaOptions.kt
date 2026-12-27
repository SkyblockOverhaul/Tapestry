package net.sbo.tapestry.editor.menu

import net.sbo.tapestry.api.editor.AreaRule
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.toggled
import net.sbo.tapestry.mods.LinkedElement
import net.sbo.tapestry.skyblock.area.Area
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

private const val ROW_HEIGHT = 20

private const val NAMED = 2

/**
 * One row that says where the element shows. A click opens the choice of areas, which takes the place of the style rows until it closes.
 * Elements that another mod draws have no such row because Tapestry cannot stop them.
 */
internal fun NodeBuilder.areaOptions(screen: HudEditorScreen, target: EditorTarget) {
    if (target is LinkedElement) return
    val id = target.editorId
    val rule = screen.settings.areas[id]
    val open = screen.menu.areasOf == id
    fun set(next: AreaRule?) = screen.configure(
        screen.settings.copy(areas = if (next == null) screen.settings.areas - id else screen.settings.areas + (id to next))
    )
    fun toggle() {
        screen.finishStyle()
        screen.menu.areasOf = if (open) null else id
        screen.refreshMenu()
    }
    div(className = "menu-section area-row") {
        span(className = "menu-label") { +"Shows" }
        chip(summary(rule), open, "Choose the islands and instances this element shows in", style = "area-open") { toggle() }
    }
    if (!open) return
    div(className = "area-picker") {
        div(className = "menu-chips") {
            chip("Everywhere", rule == null, "Shows on every island and in every game") { set(null) }
            chip("Only in", rule?.only == true, "Shows only in the places you pick below") { set(AreaRule(true, rule?.areas ?: here())) }
            chip("Not in", rule?.only == false, "Shows everywhere besides the places you pick below") { set(AreaRule(false, rule?.areas ?: here())) }
        }
        if (rule != null) div(className = "area-list") {
            for (area in Area.entries) {
                val chosen = area.name in rule.areas
                val (hint, style) = if (area.instance) "Instance" to "area instance" else "Island" to "area"
                chip(area.title, chosen, hint, style = style, key = area.name) {
                    set(rule.copy(areas = rule.areas.toggled(area.name)))
                }
            }
        }
    }
    div(className = "menu-footer") {
        button(className = "menu-link menu-end", title = "Back to the look", onClick = { toggle() }) { +"Done" }
    }
}

internal fun areaHeight(target: EditorTarget): Int = if (target is LinkedElement) 0 else ROW_HEIGHT

private fun here(): Set<String> = AreaRules.current?.let { setOf(it.name) }.orEmpty()

private fun summary(rule: AreaRule?): String {
    if (rule == null || rule.areas.isEmpty()) return "Everywhere"
    val names = Area.entries.filter { it.name in rule.areas }.map { it.title }
    val rest = names.size - NAMED
    return (if (rule.only) "Only in " else "Not in ") + names.take(NAMED).joinToString(", ") + if (rest > 0) " and $rest more" else ""
}
