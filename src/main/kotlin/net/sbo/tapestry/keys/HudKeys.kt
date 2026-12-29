package net.sbo.tapestry.keys

import com.mojang.blaze3d.platform.InputConstants
import com.google.gson.JsonObject
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.AreaRule
import net.sbo.tapestry.spotify.player.SpotifyAction

/** Shortcuts observe game input without registering entries in Minecraft controls. */
internal object HudKeys {
    val board = HudKey("board", "Show or hide scoreboard")
    val spotify = SpotifyAction.entries.map { HudKey("spotify." + it.key, it.title) }
    private val actions = listOf(board) + spotify
    private var saved = JsonObject()
    private var legacyPeek = ""
    private var elements = emptyMap<String, HudKey>()
    private var byName = emptyMap<String, List<HudKey>>()

    fun install() {
        saved = KeyStore.read()
        legacyPeek = stored("peek")
        for (action in actions) action.assign(stored(action.id))
        index()
    }

    private fun stored(id: String) = valid(saved.get(id)?.takeIf { it.isJsonPrimitive }?.asString)

    private fun valid(name: String?): String {
        if (name.isNullOrBlank()) return ""
        return runCatching { InputConstants.getKey(name).takeUnless { it == InputConstants.UNKNOWN }?.name }.getOrNull().orEmpty()
    }

    fun configure(rules: Map<String, AreaRule>) {
        elements = rules.filterValues { it.held }.mapValues { (id, rule) ->
            val name = valid(rule.key)
            elements[id]?.takeIf { it.name == name && it.toggle == rule.toggle }
                ?: HudKey(id, id, element = true, toggle = rule.toggle).apply { assign(name) }
        }
        index()
    }

    /** Gives held elements of a layout from before individual keys the former shared key. */
    fun adopt(areas: Map<String, AreaRule>) =
        areas.mapValues { (_, rule) -> if (rule.held && rule.key == null) rule.copy(key = legacyPeek) else rule }

    private fun index() {
        byName = (actions + elements.values).filter { it.name.isNotEmpty() }.groupBy { it.name }
    }

    fun element(id: String) = elements[id]

    fun label(key: HudKey) = if (key.name.isEmpty()) "Not set" else InputConstants.getKey(key.name).displayName.string

    fun bind(action: HudKey, name: String) {
        action.assign(name)
        saved.addProperty(action.id, name)
        KeyStore.save(saved)
        index()
    }

    /**
     * All other uses of the same input. A conflict is a warning so players can still group elements. The debug keys of Minecraft only work
     * together with F3, so they are none.
     * @param title Null leaves a key out.
     */
    fun conflicts(own: HudKey, title: (HudKey) -> String?): List<String> {
        if (own.name.isEmpty()) return emptyList()
        return buildList {
            for (key in byName[own.name].orEmpty()) if (key !== own) title(key)?.let(::add)
            val options = Minecraft.getInstance().options
            for (mapping in options.keyMappings) {
                if (mapping.saveString() == own.name && mapping !in options.debugKeys) add(Component.translatable(mapping.name).string)
            }
        }
    }

    @JvmStatic
    fun input(key: InputConstants.Key, down: Boolean) {
        val matches = byName[key.name] ?: return
        if (down && (!Tapestry.enabled || Minecraft.getInstance().gui.screen() != null)) return
        for (i in matches.indices) matches[i].set(down)
    }

    @JvmStatic
    fun release() {
        for (keys in byName.values) for (key in keys) key.set(false)
    }

    /** Closing a screen brings no new event for a key that is still held. */
    @JvmStatic
    fun restore() {
        val mc = Minecraft.getInstance()
        if (!Tapestry.enabled || mc.gui.screen() != null) return
        for (key in elements.values) if (!key.toggle && key.name.isNotEmpty() && held(InputConstants.getKey(key.name))) key.set(true)
    }

    //#if MC > 26.2
    //$$ private fun held(key: InputConstants.Key) = key.type == InputConstants.Type.KEYBOARD && InputConstants.isKeyDown(key.value)
    //#else
    private fun held(key: InputConstants.Key) =
        key.type == InputConstants.Type.KEYSYM && InputConstants.isKeyDown(Minecraft.getInstance().window, key.value)
    //#endif

    fun reset() {
        for (key in actions) key.reset()
        for (key in elements.values) key.reset()
    }
}
