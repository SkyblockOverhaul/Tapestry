package net.sbo.tapestry.editor.menu.options

import net.sbo.tapestry.api.editor.AreaRule
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.settings.keyChoice
import net.sbo.tapestry.editor.toggled
import net.sbo.tapestry.element.HudOrder
import net.sbo.tapestry.element.HudPiece
import net.sbo.tapestry.keys.HudKeys
import net.sbo.tapestry.mods.LinkedElement
import net.sbo.tapestry.skyblock.area.Area
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.vanilla.VanillaLayer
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
internal fun NodeBuilder.areaOptions(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    if (target is LinkedElement) return
    val id = target.editorId
    val rule = screen.settings.areas[id]
    val open = screen.menu.areasOf == id
    fun set(next: AreaRule?) = screen.configure(
        screen.settings.copy(areas = if (next == null) screen.settings.areas - id else screen.settings.areas + (id to next))
    )
    val held = rule?.held == true
    val everywhere = rule == null || rule == AreaRule(held = true)
    fun hold(on: Boolean) = set(if (everywhere) AreaRule(held = true).takeIf { on } else rule.copy(held = on))
    fun toggle() {
        screen.finishStyle()
        screen.menu.areasOf = if (open) null else id
        screen.refreshMenu()
    }
    div(className = "menu-section area-row") {
        span(className = "menu-label") { +"Shows" }
        chip(summary(rule), open, "Choose the islands and instances this element shows in", style = "area-open") { toggle() }
        layers(screen, target)
    }
    if (!open) return
    div(className = "area-picker") {
        div(className = "menu-chips") {
            chip("Everywhere", everywhere, "Shows on every island and in every game") { set(if (held) AreaRule(held = true) else null) }
            chip("Only in", !everywhere && rule.only, "Shows only in the places you pick below") { set(AreaRule(true, rule?.areas?.ifEmpty { null } ?: here(), held)) }
            chip("Not in", rule?.only == false, "Shows everywhere besides the places you pick below") { set(AreaRule(false, rule?.areas?.ifEmpty { null } ?: here(), held)) }
        }
        if (rule != null && !everywhere) div(className = "area-list") {
            for (area in Area.entries) {
                val chosen = area.name in rule.areas
                val (hint, style) = if (area.instance) "Instance" to "area instance" else "Island" to "area"
                chip(area.title, chosen, hint, style = style, key = area.name) {
                    set(rule.copy(areas = rule.areas.toggled(area.name)))
                }
            }
        }
        div(className = "area-peek") {
            span(className = "menu-label") { +"Only while holding a key" }
            chip("Off", !held) { hold(false) }
            chip("On", held, "Hides it until you hold the key. The key is the same for all elements") { hold(true) }
        }
        if (held) div(className = "area-peek") {
            span(className = "menu-label") { +(HudKeys.conflict(HudKeys.peek)?.let { "Also used by $it" } ?: "Key") }
            keyChoice(panel, HudKeys.peek)
        }
    }
    div(className = "menu-footer") {
        button(className = "menu-link menu-end", title = "Back to the look", onClick = { toggle() }) { +"Done" }
    }
}

internal fun areaHeight(target: EditorTarget): Int = if (target is LinkedElement) 0 else ROW_HEIGHT

private fun here(): Set<String> = AreaRules.current?.let { setOf(it.name) }.orEmpty()

private fun summary(rule: AreaRule?): String {
    val key = if (rule?.held == true) HudKeys.label(HudKeys.peek) + ": " else ""
    if (rule == null || rule.areas.isEmpty()) return key + "Everywhere"
    val names = Area.entries.filter { it.name in rule.areas }.map { it.title }
    val rest = names.size - NAMED
    return key + (if (rule.only) "Only in " else "Not in ") + names.take(NAMED).joinToString(", ") + if (rest > 0) " and $rest more" else ""
}

private fun NodeBuilder.layers(screen: HudEditorScreen, target: EditorTarget) {
    if (target !is HudPiece || target is VanillaLayer && target.fullScreen) return
    val layer = target.layer
    div(className = "menu-stepper") {
        button(className = "menu-icon", title = "Further back. Elements with a higher layer lie above it", disabled = layer <= HudOrder.RANGE.first,
            onClick = { screen.layer(target, layer - 1) }) { +"-" }
        span(className = "menu-layer" + if (layer != 0) " set" else "", title = "Which element lies on top where two overlap") { +"Layer $layer" }
        button(className = "menu-icon", title = "Further to the front, above elements with a lower layer", disabled = layer >= HudOrder.RANGE.last,
            onClick = { screen.layer(target, layer + 1) }) { +"+" }
    }
}
