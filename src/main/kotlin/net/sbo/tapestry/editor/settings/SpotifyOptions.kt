package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.keys.HudKeys
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.tapestry.spotify.SpotifyKeys
import net.sbo.tapestry.spotify.player.SpotifyAction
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
    val mapping = SpotifyKeys.of(action)
    val conflict = HudKeys.conflict(mapping)
    setting(action.title, if (conflict == null) "" else "Also used by $conflict") {
        div(className = "profile-actions") { keyChoice(panel, mapping) }
    }
}
