package net.sbo.tapestry.twitch

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.library.LibraryFiles
import net.sbo.tapestry.sound.SoundHandler
import net.sbo.tapestry.twitch.message.TwitchMessage
import net.sbo.tapestry.twitch.message.TwitchParser

/**
 * What the user chose for the Twitch chat.
 * @param channel The channel name in lower case, or empty for none.
 * @param events Whether subs, gifts and raids show.
 * @param sevenTv Whether the own frame draws the emotes of 7TV.
 * @param shared Whether messages from the other channels of a shared chat show.
 * @param volume The volume of the sound in percent.
 */
internal data class TwitchSettings(
    val channel: String = "",
    val place: TwitchPlace = TwitchPlace.OFF,
    val events: Boolean = true,
    val commands: Boolean = true,
    val bots: Boolean = true,
    val sevenTv: Boolean = true,
    val sound: Boolean = true,
    val soundFile: String = SoundHandler.DEFAULT_SOUND,
    val volume: Int = 40,
    val shared: Boolean = true
) {
    fun shows(message: TwitchMessage) = (events || !message.event) && (commands || !message.command) && (bots || !message.bot) &&
        (shared || message.guest == null)

    /**
     * Stored in config/tapestry/twitch.json and not in the layout. So a profile switch keeps the chat, and a shared layout never carries the
     * channel of its author.
     */
    companion object {
        private val file = TapestryFiles.config("twitch.json")

        /** Without a file, or with a broken one, the chat is off. */
        fun read(): TwitchSettings = try {
            if (!Files.exists(file)) TwitchSettings() else {
                val json = JsonParser.parseString(Files.readString(file)).asJsonObject
                fun flag(key: String) = json.get(key)?.asBoolean != false
                TwitchSettings(
                    json.get("channel")?.asString?.let(TwitchParser::channel).orEmpty(),
                    TwitchPlace.entries.firstOrNull { it.name == json.get("place")?.asString } ?: TwitchPlace.OFF,
                    flag("events"), flag("commands"), flag("bots"), flag("sevenTv"), flag("sound"),
                    json.get("soundFile")?.asString?.takeIf(LibraryFiles::safe) ?: SoundHandler.DEFAULT_SOUND, json.get("volume")?.asInt?.coerceIn(0, 100) ?: 40,
                    flag("shared")
                )
            }
        } catch (error: Exception) {
            logger.warn("Cannot read the Twitch settings", error)
            TwitchSettings()
        }

        fun write(settings: TwitchSettings) = LayoutStore.write(file, JsonObject().apply {
            addProperty("channel", settings.channel)
            addProperty("place", settings.place.name)
            addProperty("events", settings.events)
            addProperty("commands", settings.commands)
            addProperty("bots", settings.bots)
            addProperty("sevenTv", settings.sevenTv)
            addProperty("sound", settings.sound)
            addProperty("soundFile", settings.soundFile)
            addProperty("volume", settings.volume)
            addProperty("shared", settings.shared)
        })
    }
}
