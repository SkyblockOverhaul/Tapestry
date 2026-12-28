package net.sbo.tapestry.spotify

import net.minecraft.client.KeyMapping
import net.sbo.tapestry.keys.HudKeys
import net.sbo.tapestry.spotify.player.SpotifyAction

/** The keys for Spotify. */
internal object SpotifyKeys {
    private val mappings = LinkedHashMap<SpotifyAction, KeyMapping>()

    fun install() {
        for (action in SpotifyAction.entries) mappings[action] = HudKeys.register("spotify." + action.key)
    }

    fun of(action: SpotifyAction) = mappings.getValue(action)

    /** Runs every tick, also while Spotify is off, so an old press never counts later. */
    fun poll(use: (SpotifyAction) -> Unit) {
        for ((action, mapping) in mappings) while (mapping.consumeClick()) use(action)
    }
}
