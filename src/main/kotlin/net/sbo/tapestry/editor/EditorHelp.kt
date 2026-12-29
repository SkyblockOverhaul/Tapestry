package net.sbo.tapestry.editor

import net.sbo.tapestry.editor.settings.group
import net.sbo.tapestry.editor.settings.setting
import net.sbo.tapestry.editor.settings.settingsWindow
import net.sbo.tapestry.io.Links
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

/**
 * The help window. It is apart from the element list, so the scroll position and the selection there survive. Without Tapestry it only
 * explains what the editor of the host can do.
 */
internal fun NodeBuilder.editorHelp(enabled: Boolean, close: () -> Unit, tour: () -> Unit) {
    settingsWindow(if (enabled) "Tapestry help" else "SBO HUD help", close, "") {
        if (enabled) group("Start here") {
            setting("New here?", "The tour shows the basics in a minute. The guide in your browser explains every feature.") {
                chip("Guide", false, Links.GUIDE) { Links.open(Links.GUIDE) }
                button(className = "help-close", onClick = { tour() }) { +"Start tour" }
            }
            tip("Features", "Turn things on", "The first tab lists everything Tapestry can do. A switch turns it on or off, a click on the name also opens its settings.")
            tip("Search", "Find any setting", "Type what you want to change, like font, color or coin gains. A click on a result opens it at the right place.")
            tip("On screen", "Every element", "The second tab lists what is on your screen, to select, hide or lock it.")
        }
        group("Move and resize") {
            tip("Drag", "Move an element", "Grab it on the HUD or select its name in the list. Use the arrow keys to move it one pixel at a time.")
            tip("Drag an area", "Select several", "Drag from an empty spot over the elements, then drag one of them or use the arrow keys to move all. Delete hides them. Hold Ctrl to start on top of an element.")
            tip("Scroll", "Change size", "Select an element and scroll over the HUD. Point at the part you want to keep in place. The number pad + and - keys also work.")
            tip("Shift", "Fine adjustments", "Hold Shift while scaling for 1% steps, Ctrl for 50%, or both for 5%. The range is 50% to 500%.")
        }
        group("Alignment") {
            tip("G", "Grid", "Toggle the grid to place elements at regular intervals.")
            tip("S", "Snap", "Align with screen guides and other elements. Cyan lines show the alignment.")
            tip("Spacing", "Equal gaps", "In a row of elements, Snap also matches the gap between neighbors. Pink markers show both equal gaps.")
            tip("Shift + drag", "Grid only", "Use the grid and screen guides while ignoring other elements.")
            tip("Alt + drag", "Move freely", if (enabled) "Hold Alt before dragging to pull one element out of a group and bypass snapping." else "Bypass both snapping and the grid.")
            if (enabled) tip("L", "Link", "Group elements whose edges snap together. Turn it off to snap without grouping.")
            if (enabled) tip("Group", "Join touching edges", "With Snap and Link on, release when the other element turns green. Drag either member to move both. Select Detach to unlink one.")
        }
        group("Element controls") {
            if (enabled) {
                tip("Click", "Element settings", "Click a HUD element without dragging it, or right-click it or its list row. Drag the menu title to move it. Click outside or press Esc to close it.")
                tip("Click again", "Reach what lies below", "Another click on the same spot goes on to the next element below it. Then drag it out from under the others.")
                tip("Layer", "What lies on top", "The number in the menu of an element. A higher one draws above a lower one where two overlap.")
                tip("Codes", "Color your texts", "Texts and labels take the codes of Minecraft with &, like &a for green, &l for bold and &r for normal. Write && for a real &.")
                tip("Pet", "Your active pet", "Open the Pets menu once so Tapestry knows your pets, and turn on the Pet widget with /widget for exact XP.")
                tip("Hold / Toggle", "Peek at an element", "Click Shows on an element, pick Hold or Toggle and set its key. Manage shortcuts under Tapestry settings > Keybinds.")
                tip("Copy style", "Reuse a look", "Open Copy style in a menu and click the element to copy on the HUD. Apply to does the reverse for as many elements as you click. Text and bar colors stay unless you copy them too. Simple at the top of a menu hides the fine tuning.")
                tip("SkyBlock", "Stats and scoreboard", "The action bar has two switches in its menu: Stats turns Health, Mana and more into own elements, Text styles what is left over. Both are also in the Features tab.")
                tip("Tab list", "Own cards", "Its Widgets tab moves, hides and colors every card. It draws here only while selected.")
                tip("Chat", "Own look", "Ctrl + F searches the open chat and a right click copies a whole message. Width, height and line spacing stay in the Minecraft chat settings, so every chat mod keeps working.")
                tip("Twitch", "Your stream chat", "Set up your channel in the Features tab. The messages show in the Minecraft chat or in an own frame. The frame draws 7TV emotes and every new message can play your own sound. Open the Minecraft chat to scroll the frame. No login needed.")
                tip("Bars", "Automatic maximum", "If no maximum is reported, the highest value seen in this SkyBlock session sets the scale. Switching islands keeps it.")
                tip("Mana", "Combine Overflow Mana", "Select Bar or Both on Mana and enable Combine. Purple shows current Overflow Mana. Blue shows regular Mana. Text mode restores both elements.")
                tip("Delete", "Hide or show", "Hide the selection. Click the crossed-out eye in the list to bring it back.", "eye")
                tip("Lock", "Keep in place", "Lock an element to prevent accidental moves. Unlock it in the list before moving its group.", "lock")
            }
            tip("Reset", "Restore defaults", "Reset the position and scale of this element.", "reset")
            tip("Ctrl + Z", "Undo", "Reverse the last edit, including a group move. Use Ctrl + Y or Ctrl + Shift + Z to redo it.")
        }
        if (enabled) group("Sources and previews") {
            tip("Sources", "Choose what to edit", "Turn SBO off to clear its overlays from the preview. With Vanilla off, Minecraft elements stay dimmed for reference.")
            tip("Inactive", "Preview a missing element", "Show inactive lists elements of the selected sources that are not on screen right now, like Diana overlays outside the hub. They show as an outline. Select one to see the whole element and place it.")
            tip("Game", "Set the base layout", "Chat and Inventory start with this layout. Edits in either preview apply only to that screen.")
        }
        group("Editor window") {
            tip("Panel", "Arrange the window", "Drag the title to move the panel or a corner to resize it. Collapse it to reach elements underneath.")
            tip("B", "Background blur", "Toggle the blur behind the editor.")
            if (enabled) tip("Settings", "Tapestry settings", "Select the gear in the panel header for layout profiles, sharing and fonts. Turn Tapestry off there.", "settings")
            else tip("Tapestry", "Use Tapestry", "Select Use Tapestry at the bottom to edit Minecraft and SkyBlock elements as well.")
            tip("H / Esc", "Return to editing", "Close this guide. In the editor, Esc clears your selection first. Done saves and exits.")
        }
    }
}

private fun NodeBuilder.tip(key: String, heading: String, detail: String, icon: String? = null) {
    div(className = "help-item") {
        div(className = "help-shortcut") {
            if (icon != null) glyph(icon, heading)
            span(className = "help-key") { +key }
        }
        div(className = "help-copy") {
            div(className = "help-label") { +heading }
            div(className = "help-detail") { +detail }
        }
    }
}
