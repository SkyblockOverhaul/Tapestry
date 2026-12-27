package net.sbo.tapestry.editor.panel

import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.stripButton
import net.sbo.tapestry.editor.toggled
import net.sbo.tapestry.mods.ModHud
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

/** One switch per source of elements: the host, Vanilla and every mod with a plugin. Behind them the switches for inactive elements. */
internal fun NodeBuilder.sources(panel: EditorPanel) {
    val screen = panel.screen
    val prefs = screen.settings
    val rows = panel.rows
    val showInactive = prefs.showInactive
    val inactiveCount = rows.count { screen.active(it) && screen.inactive(it) }
    div(className = "strip wrap") {
        Tapestry.sourceLabel?.let { label ->
            stripButton(label, prefs.sbo, "Shows the elements of $label in the editor") { screen.configure(prefs.copy(sbo = !prefs.sbo)) }
        }
        stripButton("Vanilla", prefs.vanilla, "Shows the elements of Minecraft and Tapestry in the editor") {
            screen.configure(prefs.copy(vanilla = !prefs.vanilla))
        }
        for (mod in ModHud.mods) stripButton(mod.name, mod.id !in prefs.hiddenMods, "Shows the elements of ${mod.name} in the editor", key = mod.id) {
            screen.configure(prefs.copy(hiddenMods = prefs.hiddenMods.toggled(mod.id)))
        }
        stripButton((if (showInactive) "Hide" else "Show") + " inactive ($inactiveCount)", showInactive,
            "Show elements of the selected sources that are not on screen right now. Select one to preview it", inactiveCount == 0 && !showInactive) {
            if (!showInactive) panel.finder.clear()
            else if (screen.selected?.let(screen::inactive) == true) screen.select(null)
            panel.listScroll.revealSelector = if (showInactive) null else ".missing"
            screen.configure(prefs.copy(showInactive = !showInactive))
        }
        if (showInactive && rows.any { screen.active(it) && screen.inactive(it) && it.livePreview }) {
            stripButton("Draw all", prefs.drawInactive, "Draw inactive elements in full instead of as an outline") {
                screen.configure(prefs.copy(drawInactive = !prefs.drawInactive))
            }
        }
    }
}

/** The tabs Game, Chat and Inventory. A star marks a context where elements have own positions, and a line below tells how many. */
internal fun NodeBuilder.contexts(panel: EditorPanel) {
    val screen = panel.screen
    val prefs = screen.settings
    val rows = panel.rows
    div(className = "strip tabs") {
        for (mode in HudContext.entries) {
            val own = if (mode == HudContext.GAME) 0 else rows.count { screen.ownIn(it, mode) }
            val name = contextName(mode)
            val hint = when {
                mode == HudContext.GAME -> "Base positions. Chat and Inventory follow them"
                own == 0 -> "$name follows Game"
                else -> "$name has own positions for $own elements"
            }
            button(className = (if (mode == prefs.context) "on" else "") + if (own > 0) " custom" else "", title = hint,
                onClick = { screen.configure(prefs.copy(context = mode)) }) {
                +name
                if (own > 0) span(className = "tab-dot") { +"*" }
            }
        }
    }
    if (prefs.context != HudContext.GAME) {
        val owned = rows.filter { screen.ownIn(it, prefs.context) }
        div(className = "strip context-note") {
            val name = contextName(prefs.context)
            span(className = "readout") {
                +if (owned.isEmpty()) "$name uses the Game positions" else "$name: ${owned.size} own positions"
            }
            if (owned.isNotEmpty()) {
                button(title = "Move every element back to its Game position in $name",
                    onClick = { screen.followGame(owned) }) { +"Use Game" }
            }
        }
    }
}

internal fun contextName(mode: HudContext) = mode.name.lowercase().replaceFirstChar(Char::uppercaseChar)
