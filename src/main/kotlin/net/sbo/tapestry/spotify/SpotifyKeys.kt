package net.sbo.tapestry.spotify

import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier

/** The keys for Spotify. They are normal Minecraft keybinds, so they also show in the controls. None of them is set at the start. */
internal object SpotifyKeys {
    private val mappings = LinkedHashMap<SpotifyAction, KeyMapping>()

    fun install() {
        val category = KeyMapping.Category.register(Identifier.parse("tapestry:tapestry"))
        for (action in SpotifyAction.entries) mappings[action] = KeyMappingHelper.registerKeyMapping(
            KeyMapping("key.tapestry.spotify." + action.key, InputConstants.UNKNOWN.value, category)
        )
    }

    /** Runs every tick, also while Spotify is off, so an old press never counts later. */
    fun poll(use: (SpotifyAction) -> Unit) {
        for ((action, mapping) in mappings) while (mapping.consumeClick()) use(action)
    }

    fun label(action: SpotifyAction): String = mappings.getValue(action).let { if (it.isUnbound) "Not set" else it.translatedKeyMessage.string }

    fun bind(action: SpotifyAction, key: InputConstants.Key) {
        mappings.getValue(action).setKey(key)
        KeyMapping.resetMapping()
        Minecraft.getInstance().options.save()
    }

    /** The name of another keybind with the same key, or null. */
    fun conflict(action: SpotifyAction): String? {
        val own = mappings.getValue(action)
        if (own.isUnbound) return null
        val key = KeyMappingHelper.getBoundKeyOf(own)
        val other = Minecraft.getInstance().options.keyMappings.firstOrNull { it !== own && KeyMappingHelper.getBoundKeyOf(it) == key } ?: return null
        return Component.translatable(other.name).string
    }
}
