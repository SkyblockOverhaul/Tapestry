package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.keys.HudKey
import net.sbo.tapestry.keys.HudKeys
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div

/** The element list follows the active layout. The actions above it work across profiles. */
internal fun NodeBuilder.keybindWindow(panel: EditorPanel, close: () -> Unit) {
    settingsWindow("Keybinds", close) {
        group("HUD") {
            div(className = "help-detail color-note") { +"Click a key, then press a key or mouse button. Esc clears it." }
            shortcut(panel, HudKeys.board)
        }
        group("Spotify") {
            for (key in HudKeys.spotify) shortcut(panel, key)
            div(className = "twitch-status") {
                +if (panel.screen.settings.spotifyHud) SpotifyHud.status else "Enable the Spotify widget to use these keys."
            }
        }
        group("Element visibility") {
            div(className = "help-detail color-note") { +"Open Shows on an element to add a shortcut or switch between Hold and Toggle." }
            for (row in panel.rows) HudKeys.element(row.editorId)?.let { shortcut(panel, it) }
        }
    }
}

private fun NodeBuilder.shortcut(panel: EditorPanel, key: HudKey) {
    val title = keyTitle(panel, key) ?: return
    val mode = if (!key.element) "" else if (key.toggle) "Toggle" else "Hold"
    val conflict = conflictText(panel, key)
    val detail = if (conflict == null) mode else if (mode.isEmpty()) conflict else "$mode · $conflict"
    setting(title, detail) {
        div(className = "profile-actions") { keyChoice(panel, key, conflict) }
    }
}
