package net.sbo.tapestry.twitch.emote

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.client.Minecraft
import net.sbo.tapestry.io.Web
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.twitch.frame.TwitchFrame
import net.sbo.tapestry.twitch.message.TwitchMessage
import net.sbo.tapestry.twitch.message.TwitchPart

/**
 * The emotes of 7TV for the Twitch frame: the global ones and the ones of the channel. Twitch does not know them, so they arrive as plain
 * words and get replaced here. The public API needs no login.
 * All state belongs to the client thread. Only the download runs on another one.
 */
internal object SevenTv {
    private const val API = "https://7tv.io/v3/"
    private const val RELOAD_MS = 600_000L
    private const val RETRY_MS = 60_000L
    private var emotes = emptyMap<String, SevenTvEmote>()
    private var sizes = emptyMap<String, Int>()
    private var room: String? = null
    private var loading = false
    private var nextAt = 0L
    private var revision = 0

    /** Keeps the lists up to date. Runs every tick while the frame shows them. */
    fun follow(channel: String) {
        if (loading || channel == room && GameClock.now() < nextAt) return
        if (channel != room) {
            room = channel
            use(emptyList())
        }
        loading = true
        Thread.ofVirtual().name("Tapestry 7TV").start {
            val found = try {
                SevenTvEmote.list(get("emote-sets/global")) + SevenTvEmote.list(get("users/twitch/$channel")?.get("emote_set") as? JsonObject)
            } catch (error: Exception) {
                logger.debug("Cannot load the 7TV emotes", error)
                null
            }
            Minecraft.getInstance().execute {
                loading = false
                nextAt = GameClock.now() + if (found == null) RETRY_MS else RELOAD_MS
                if (found != null && room == channel) use(found)
            }
        }
    }

    /** A later emote wins over an earlier one with the same name, so the channel comes last. */
    private fun use(list: List<SevenTvEmote>) {
        val next = list.associateBy { it.name }
        if (next == emotes) return
        emotes = next
        sizes = next.values.associate { it.key to it.bytes }
        revision++
        TwitchFrame.dirty = true
    }

    /** A user without 7TV does not exist there. That is null and no error. */
    private fun get(path: String): JsonObject? {
        val answer = Web.text(API + path)
        if (answer.statusCode() == 404) return null
        check(answer.statusCode() == 200) { "7TV answered ${answer.statusCode()}" }
        return JsonParser.parseString(answer.body()).asJsonObject
    }

    fun bytes(key: String): Int? = sizes[key]

    /** Cuts a message at the emotes of 7TV. The message keeps the result until the lists change. */
    fun parts(message: TwitchMessage): List<TwitchPart> {
        if (emotes.isEmpty()) return message.parts
        message.rich?.let { if (message.richRevision == revision) return it }
        message.richRevision = revision
        return SevenTvEmote.split(message.parts, if (message.event) 1 else 0, emotes).also { message.rich = it }
    }
}
