package net.sbo.tapestry.editor.menu

import kotlin.math.roundToInt
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.menuIcon
import net.sbo.tapestry.editor.panel.contextName
import net.sbo.tapestry.vanilla.chat.input.ChatInputPlace
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

internal fun NodeBuilder.tools(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    val disabled = target.locked || target.hidden
    div(className = "menu-row") {
        val eye = if (target.hidden) "Show" else "Hide"
        if (target.hideable) menuIcon(if (target.hidden) "eye-off" else "eye", eye, if (target.hidden) "marked" else "") { screen.hide(target) }
        val lock = if (target.locked) "Unlock" else "Lock"
        menuIcon(if (target.locked) "lock" else "unlock", lock, if (target.locked) "marked" else "") { screen.lock(target) }
        val game = screen.settings.context == HudContext.GAME
        menuIcon("reset", if (game) "Reset position and scale" else "Back to the Game position") { screen.reset(target) }
        if (screen.grouped(target)) {
            chip("Detach", hint = "Leave the group") { screen.detach(target) }
        }
        if (target.styleParts.isNotEmpty()) {
            chip("Copy style", hint = "Copy the look from or to another element", style = "menu-copy") {
                screen.finishStyle()
                panel.menu.copying(screen, true)
                panel.changed()
            }
        }
        if (target !== ChatInputPlace) div(className = "menu-stepper") {
            button(className = "menu-icon", title = "Smaller", disabled = disabled || target.scale <= 0.5f,
                onClick = { screen.adjustScale(target, -0.1f) }) { +"-" }
            span(className = "menu-scale") { +((target.scale * 100).roundToInt().toString() + "%") }
            button(className = "menu-icon", title = "Larger", disabled = disabled || target.scale >= 5f,
                onClick = { screen.adjustScale(target, 0.1f) }) { +"+" }
        }
    }
}

/** Shows whether the element has its own placement in this context. Use everywhere copies it to Game, Chat and Inventory. */
internal fun NodeBuilder.placement(screen: HudEditorScreen, target: EditorTarget) {
    if (!placed(screen, target)) return
    val mode = screen.settings.context
    div(className = "menu-section") {
        span(className = "menu-hint") {
            +when {
                screen.ownIn(target, mode) -> "Own position in ${contextName(mode)}"
                mode == HudContext.GAME -> "Chat or Inventory differ"
                else -> "Follows the Game position"
            }
        }
        chip("Use everywhere", hint = "Use this position and scale in Game, Chat and Inventory") { screen.useEverywhere(target) }
    }
}

internal fun placed(screen: HudEditorScreen, target: EditorTarget) =
    screen.settings.context != HudContext.GAME || target.snapshot().overrides.isNotEmpty()
