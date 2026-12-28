package net.sbo.tapestry.twitch.emote

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import net.sbo.tapestry.twitch.message.TwitchParser
import net.sbo.tapestry.twitch.message.TwitchPart

internal data class SevenTvEmote(val name: String, val key: String, val over: Boolean, val bytes: Int) {
    companion object {
        const val PREFIX = "7tv-"
        private const val HOST = "https://cdn.7tv.app/emote/"

        /** An animated emote takes a texture per picture. Above this it loads smaller or stands still. */
        private const val MAX_BYTES = 1_500_000L

        private const val OVERLAY = 1

        /** The id becomes part of a link and a file name, so nothing else may be in it. */
        private val validId = Regex("[A-Za-z0-9]{1,40}")

        fun link(key: String): String = HOST + key.removePrefix(PREFIX).replaceFirst('-', '/') + ".webp"

        /** Reads an emote set. Entries with missing or strange values are left out. A channel without 7TV has no set. */
        fun list(set: JsonObject?): List<SevenTvEmote> {
            val entries = set?.get("emotes") as? JsonArray ?: return emptyList()
            return entries.mapNotNull {
                try {
                    read(it.asJsonObject)
                } catch (_: RuntimeException) {
                    null
                }
            }
        }

        private fun read(entry: JsonObject): SevenTvEmote? {
            val data = entry.getAsJsonObject("data")
            val id = data["id"].asString
            val name = TwitchParser.clean(entry["name"].asString)
            if (!validId.matches(id) || name.isEmpty() || name.any { it.isWhitespace() }) return null
            val files = data.getAsJsonObject("host").getAsJsonArray("files").map { it.asJsonObject }
            val over = (entry["flags"]?.asInt ?: 0) and OVERLAY != 0
            for (size in listOf("2x", "1x")) {
                val file = files.firstOrNull { it["name"].asString == "$size.webp" } ?: continue
                val bytes = picture(file) * file["frame_count"].asLong.coerceAtLeast(1)
                if (bytes in 1..MAX_BYTES) return SevenTvEmote(name, "$PREFIX$id-$size", over, bytes.toInt())
            }
            val still = files.firstOrNull { it["name"].asString == "2x.webp" } ?: return null
            return SevenTvEmote(name, "$PREFIX$id-2x_static", over, picture(still).coerceIn(1, MAX_BYTES).toInt())
        }

        private fun picture(file: JsonObject) = file["width"].asLong * file["height"].asLong * 4

        /**
         * Replaces the words that are emotes, from the piece [from] on. The space in front of an emote that lies on top of another one goes
         * away. Returns [parts] itself when there is no emote.
         */
        fun split(parts: List<TwitchPart>, from: Int, emotes: Map<String, SevenTvEmote>): List<TwitchPart> {
            val out = ArrayList<TwitchPart>()
            for ((i, part) in parts.withIndex()) if (i < from || part.emote != null) out += part else words(part.text, emotes, out)
            return if (out == parts) parts else out
        }

        private fun words(text: String, emotes: Map<String, SevenTvEmote>, out: ArrayList<TwitchPart>) {
            val plain = StringBuilder()
            var at = 0
            while (at < text.length) {
                val space = text[at].isWhitespace()
                var end = at + 1
                while (end < text.length && text[end].isWhitespace() == space) end++
                val word = text.substring(at, end)
                val emote = if (space) null else emotes[word]
                at = end
                if (emote == null) {
                    plain.append(word)
                    continue
                }
                val over = emote.over && plain.isBlank() && out.lastOrNull()?.emote != null
                if (!over && plain.isNotEmpty()) out += TwitchPart(plain.toString())
                plain.clear()
                out += TwitchPart(word, emote.key, over)
            }
            if (plain.isNotEmpty()) out += TwitchPart(plain.toString())
        }
    }
}
