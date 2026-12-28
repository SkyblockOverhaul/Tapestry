package net.sbo.tapestry.keys

import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier

/** The keybinds of Tapestry. They are normal ones of Minecraft, so they also show in its controls. None of them is set at the start. */
internal object HudKeys {
    private val category by lazy { KeyMapping.Category.register(Identifier.parse("tapestry:tapestry")) }

    /** Elements that hide until a key is held show while this one is. */
    lateinit var peek: KeyMapping
        private set

    fun install() {
        peek = register("peek")
    }

    /** The [name] is the end of the translation key. Call it once while the game starts. */
    fun register(name: String): KeyMapping =
        KeyMappingHelper.registerKeyMapping(KeyMapping("key.tapestry.$name", InputConstants.UNKNOWN.value, category))

    fun label(key: KeyMapping): String = if (key.isUnbound) "Not set" else key.translatedKeyMessage.string

    fun bind(mapping: KeyMapping, key: InputConstants.Key) {
        mapping.setKey(key)
        KeyMapping.resetMapping()
        Minecraft.getInstance().options.save()
    }

    /** The name of another keybind with the same key, or null. */
    fun conflict(own: KeyMapping): String? {
        if (own.isUnbound) return null
        val key = KeyMappingHelper.getBoundKeyOf(own)
        val other = Minecraft.getInstance().options.keyMappings.firstOrNull { it !== own && KeyMappingHelper.getBoundKeyOf(it) == key } ?: return null
        return Component.translatable(other.name).string
    }
}
