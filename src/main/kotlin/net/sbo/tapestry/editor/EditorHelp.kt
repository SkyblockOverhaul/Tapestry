package net.sbo.tapestry.editor

import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.modal
import net.sbo.weaveui.core.dsl.scroll
import net.sbo.weaveui.core.dsl.span

/** Keep help outside the element list so its scroll position and selection survive. */
internal fun NodeBuilder.editorHelp(enabled: Boolean, close: () -> Unit) {
    modal(open = true, onClose = close, className = "editor-help") {
        div(className = "help-header") {
            div(className = "help-title") { +if (enabled) "Tapestry help" else "SBO HUD help" }
            button(className = "help-close", title = "Close help (Esc)", onClick = { close() }) { +"Close" }
        }
        scroll(className = "help-body weaveui-autohide") {
            section("Move and resize") {
                tip("Drag", "Move an element", "Grab it on the HUD or select its name in the list. Use the arrow keys to move it one pixel at a time.")
                tip("Scroll", "Change size", "Select an element and scroll over the HUD. Point at the part you want to keep in place. The number pad + and - keys also work.")
                tip("Shift", "Fine adjustments", "Hold Shift while scaling for 1% steps, Ctrl for 50%, or both for 5%. The range is 50% to 500%.")
            }
            section("Alignment") {
                tip("G", "Grid", "Toggle the grid to place elements at regular intervals.")
                tip("S", "Snap", "Align with screen guides and other elements. Cyan lines show the alignment.")
                tip("Spacing", "Equal gaps", "In a row of elements, Snap also matches the gap between neighbors. Pink markers show both equal gaps.")
                tip("Shift + drag", "Grid only", "Use the grid and screen guides while ignoring other elements.")
                tip("Alt + drag", "Move freely", if (enabled) "Hold Alt before dragging to pull one element out of a group and bypass snapping." else "Bypass both snapping and the grid.")
                if (enabled) tip("L", "Link", "Group elements whose edges snap together. Turn it off to snap without grouping.")
                if (enabled) tip("Group", "Join touching edges", "With Snap and Link on, release when the other element turns green. Drag either member to move both. Select Detach to unlink one.")
            }
            section("Element controls") {
                if (enabled) {
                    tip("Click", "Element settings", "Click a HUD element without dragging it, or right-click it or its list row. Drag the menu title to move it. Click outside or press Esc to close it.")
                    tip("Copy style", "Reuse a look", "Open Copy style in a menu and click the element to copy on the HUD. Apply to does the reverse for as many elements as you click. Text and bar colors stay unless you copy them too. Simple at the top of a menu hides the fine tuning.")
                    tip("SkyBlock", "Stats and scoreboard", "Click the vanilla action bar or scoreboard to enable its replacement. Choose Use vanilla in the Frame tab of the custom scoreboard or any stat to switch back.")
                    tip("Tab list", "Own cards", "Turn it on in the Tapestry settings, then find Tab list in the search. Its Widgets tab moves, hides and colors every card. It draws here only while selected.")
                    tip("Chat", "Own look", "Click the chat and choose Use custom chat. Ctrl + F searches the open chat and a right click copies a whole message. Width, height and line spacing stay in the Minecraft chat settings, so every chat mod keeps working.")
                    tip("Bars", "Automatic maximum", "If no maximum is reported, the highest value seen in this SkyBlock session sets the scale. Switching islands keeps it.")
                    tip("Mana", "Combine Overflow Mana", "Select Bar or Both on Mana and enable Combine. Purple shows current Overflow Mana. Blue shows regular Mana. Text mode restores both elements.")
                    tip("Delete", "Hide or show", "Hide the selection. Click the crossed-out eye in the list to bring it back.", "eye")
                    tip("Lock", "Keep in place", "Lock an element to prevent accidental moves. Unlock it in the list before moving its group.", "lock")
                }
                tip("Reset", "Restore defaults", "Reset the position and scale of this element.", "reset")
                tip("Ctrl + Z", "Undo", "Reverse the last edit, including a group move. Use Ctrl + Y or Ctrl + Shift + Z to redo it.")
            }
            if (enabled) section("Sources and previews") {
                tip("Sources", "Choose what to edit", "Turn SBO off to clear its overlays from the preview. With Vanilla off, Minecraft elements stay dimmed for reference.")
                tip("Inactive", "Preview a missing element", "Show inactive lists elements of the selected sources that are not on screen right now, like Diana overlays outside the hub. They show as an outline. Select one to see the whole element and place it.")
                tip("Game", "Set the base layout", "Chat and Inventory start with this layout. Edits in either preview apply only to that screen.")
            }
            section("Editor window") {
                tip("Panel", "Arrange the window", "Drag the title to move the panel or a corner to resize it. Collapse it to reach elements underneath.")
                tip("B", "Background blur", "Toggle the blur behind the editor.")
                if (enabled) tip("Settings", "Tapestry settings", "Select the gear in the panel header. Turn Tapestry off there.", "settings")
                else tip("Tapestry", "Use Tapestry", "Select Use Tapestry at the bottom to edit Minecraft and SkyBlock elements as well.")
                tip("H / Esc", "Return to editing", "Close this guide. In the editor, Esc clears your selection first. Done saves and exits.")
            }
        }
    }
}

private fun NodeBuilder.section(label: String, content: NodeBuilder.() -> Unit) {
    div(className = "help-section") {
        div(className = "help-heading") { +label }
        content()
    }
}

private fun NodeBuilder.tip(key: String, heading: String, detail: String, icon: String? = null) {
    div(className = "help-item") {
        div(className = "help-shortcut") {
            if (icon != null) img("tapestry:icons/$icon.svg", className = "glyph", alt = heading)
            span(className = "help-key") { +key }
        }
        div(className = "help-copy") {
            div(className = "help-label") { +heading }
            div(className = "help-detail") { +detail }
        }
    }
}
