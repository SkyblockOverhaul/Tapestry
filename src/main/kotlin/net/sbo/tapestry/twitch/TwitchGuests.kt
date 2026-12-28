package net.sbo.tapestry.twitch

import com.google.gson.JsonParser
import net.minecraft.client.Minecraft
import net.sbo.tapestry.io.Web
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.twitch.emote.TwitchEmotes
import net.sbo.tapestry.twitch.frame.TwitchFrame
import net.sbo.tapestry.twitch.message.TwitchParser

/**
 * The other channels of a shared chat. Twitch only sends their ids and tells names to nobody without a login, so a public API is asked once
 * per channel. All state belongs to the client thread.
 */
internal object TwitchGuests {
    /** Stands for a guest in the examples of the editor. */
    const val EXAMPLE = "example"
    const val UNKNOWN = "Guest"

    /** Starts the key of a profile picture for [TwitchEmotes]. */
    const val PREFIX = "logo-"
    private const val API = "https://api.ivr.fi/v2/twitch/user?id="
    private const val PICTURES = "https://static-cdn.jtvnw.net/"
    private const val MAX_NAME = 25
    private const val RETRY_MS = 60_000L
    private val known = hashMapOf(EXAMPLE to Guest("Friend", null))
    private val links = HashMap<String, String>()
    private val retryAt = HashMap<String, Long>()

    /** [picture] is the key for [TwitchEmotes]. */
    class Guest(val name: String, val picture: String?)

    /** Null until the answer is there. The first call for a channel asks for it. */
    fun of(room: String): Guest? {
        known[room]?.let { return it }
        val now = GameClock.now()
        if (now < retryAt.getOrDefault(room, 0L)) return null
        retryAt[room] = now + RETRY_MS
        Thread.ofVirtual().name("Tapestry guest").start {
            try {
                val (name, link) = ask(room)
                Minecraft.getInstance().execute {
                    val key = link?.let { PREFIX + room + "-" + Integer.toHexString(it.hashCode()) }
                    if (key != null) links[key] = link
                    known[room] = Guest(name, key)
                    TwitchFrame.dirty = true
                }
            } catch (error: Exception) {
                logger.debug("Cannot find the shared chat channel $room", error)
            }
        }
        return null
    }

    private fun ask(room: String): Pair<String, String?> {
        val answer = Web.text(API + room)
        check(answer.statusCode() == 200) { "The API answered ${answer.statusCode()}" }
        val user = JsonParser.parseString(answer.body()).asJsonArray.first().asJsonObject
        val name = TwitchParser.clean(user["displayName"].asString).take(MAX_NAME)
        val picture = user["logo"]?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.startsWith(PICTURES) }
        return name to picture?.replace("600x600", "70x70")
    }

    fun link(key: String): String = links.getValue(key)
}
