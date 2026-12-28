package net.sbo.tapestry.vanilla.chat.hide

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import java.util.IdentityHashMap
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.mixin.chat.ChatComponentAccessor
import net.sbo.tapestry.vanilla.chat.ChatHistory

/**
 * The messages the user does not want to see. They only miss on the display. Minecraft keeps them, so other mods still read them and they
 * come back once their rule is gone. It works with the custom and with the normal chat.
 *
 * The rules lie in config/tapestry/hidden-messages.json and not in the layout, so a shared layout never hides messages of somebody else.
 */
internal object ChatHider {
    private const val MAX_RULES = 200
    private const val PREVIEW = 500
    private const val MAX_ANSWERS = 6000
    private val file = TapestryFiles.config("hidden-messages.json")

    var rules: List<HiddenMessage> = emptyList()
        private set
    private var used: List<HiddenMessage> = emptyList()

    /** The answers for messages that were asked before. A new wrap of the chat asks for its whole history again. */
    private val answers = IdentityHashMap<GuiMessage, Boolean>()
    /** A file that could not be read is kept at the next change, so a typo in it does not cost all rules. */
    private var unreadable = false
    val active get() = used.isNotEmpty() && Tapestry.enabled

    fun install() {
        rules = read()
        used = rules.filter { it.on }
    }

    fun hides(message: GuiMessage): Boolean {
        if (answers.size > MAX_ANSWERS) answers.clear()
        return answers.getOrPut(message) { ask(message) }
    }

    private fun ask(message: GuiMessage): Boolean {
        val text = text(message)
        for (i in used.indices) if (used[i].matches(text)) return true
        return false
    }

    fun text(message: GuiMessage) = ChatHistory.plain(message).replace('\n', ' ').trim()

    fun add(rule: HiddenMessage) = apply(listOf(rule) + rules.filter { it.text != rule.text || it.regex != rule.regex })

    fun remove(rule: HiddenMessage) = apply(rules - rule)

    fun toggle(rule: HiddenMessage) = apply(rules.map { if (it == rule) it.copy(on = !it.on) else it })

    private fun apply(next: List<HiddenMessage>) {
        rules = next.take(MAX_RULES)
        used = rules.filter { it.on }
        answers.clear()
        write()
        Minecraft.getInstance().gui.hud.chat.rescaleChat()
    }

    /** The newest messages, for the preview of a rule. */
    fun recent(): List<String> =
        (Minecraft.getInstance().gui.hud.chat as ChatComponentAccessor).`tapestry$messages`().asSequence().take(PREVIEW).map(::text).filter { it.isNotEmpty() }.toList()

    fun suggest(message: GuiMessage): String {
        val players = Minecraft.getInstance().connection?.onlinePlayers.orEmpty()
        return HiddenMessage.suggest(text(message), players.map { it.profile.name })
    }

    private fun read(): List<HiddenMessage> = try {
        if (!Files.exists(file)) emptyList() else JsonParser.parseString(Files.readString(file)).asJsonObject.getAsJsonArray("rules").mapNotNull(::rule)
    } catch (error: Exception) {
        logger.warn("Cannot read the hidden messages", error)
        unreadable = true
        emptyList()
    }

    private fun rule(entry: JsonElement): HiddenMessage? = try {
        val json = entry.asJsonObject
        HiddenMessage(json.get("text").asString, json.get("regex")?.asBoolean == true, json.get("on")?.asBoolean != false)
    } catch (error: RuntimeException) {
        logger.warn("Left out a broken hidden message", error)
        null
    }

    private fun write() {
        if (unreadable) TapestryFiles.keepBroken(file)
        unreadable = false
        val list = JsonArray()
        for (rule in rules) list.add(JsonObject().apply {
            addProperty("text", rule.text)
            addProperty("regex", rule.regex)
            addProperty("on", rule.on)
        })
        LayoutStore.write(file, JsonObject().apply { add("rules", list) })
    }
}
