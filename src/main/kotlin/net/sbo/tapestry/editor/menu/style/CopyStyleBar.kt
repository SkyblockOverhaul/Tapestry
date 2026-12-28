package net.sbo.tapestry.editor.menu.style

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.check
import net.sbo.tapestry.editor.chip
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

/**
 * The small bar shown while picking. Copy from takes the look of one element and returns to the settings. Apply to writes this look onto
 * every clicked one.
 */
internal fun NodeBuilder.copyStyle(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    val menu = panel.menu
    fun change(action: () -> Unit) {
        action()
        panel.changed()
    }
    div(className = "menu-chips style-parts") {
        chip("Copy from", !menu.copyTo, "${target.label} takes the look of another element") { change { menu.copyTo = false } }
        chip("Apply to", menu.copyTo, "Other elements take the look of ${target.label}") { change { menu.copyTo = true } }
    }
    span(className = "copy-hint") {
        +if (menu.copyTo) "Click every element on the HUD that should look like ${target.label}."
        else "Click an element on the HUD. ${target.label} takes its look."
    }
    check("Also copy text and bar colors", menu.copyColors, "Off keeps for example Health red and Mana blue", "copy-colors") {
        change { menu.copyColors = !menu.copyColors }
    }
    div(className = "menu-footer") {
        button(className = "menu-link", title = "Back to the settings (Esc)", onClick = { change { menu.copying(screen, false) } }) {
            +if (menu.copied.isEmpty()) "Cancel" else "Done"
        }
    }
}
