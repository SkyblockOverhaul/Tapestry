package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.spotify.SpotifyAction
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.tapestry.spotify.SpotifyKeys
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div

/** The keybinds for Spotify. A click on one waits for the next key or mouse button. */
internal fun NodeBuilder.spotifyWindow(panel: EditorPanel, close: () -> Unit) {
    settingsWindow("Spotify keybinds", close) {
        div(className = "help-section") {
            for (action in SpotifyAction.entries) keybind(panel, action)
            div(className = "twitch-status") { +SpotifyHud.status }
        }
    }
}

private fun NodeBuilder.keybind(panel: EditorPanel, action: SpotifyAction) {
    val waiting = panel.binding == action
    val conflict = SpotifyKeys.conflict(action)
    setting(action.title, if (conflict == null) "" else "Also used by $conflict") {
        div(className = "profile-actions") {
            chip(if (waiting) "Press a key" else SpotifyKeys.label(action), waiting, "Click, then press a key. Esc removes it", style = "key-choice") {
                panel.bind(if (waiting) null else action)
            }
        }
    }
}
