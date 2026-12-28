package net.sbo.tapestry.twitch.message

/**
 * Reads lines of the Twitch chat server. It speaks IRC with tags in front, like `@color=#FF0000;display-name=Ann;emotes=25:0-4
 * :ann!ann@ann.tmi.twitch.tv PRIVMSG #channel :Kappa hi`.
 * Nothing here keeps state, so the network thread can call it.
 */
internal object TwitchParser {
    private const val HOST = "twitch.tv/"
    private const val ACTION = "\u0001ACTION "
    private const val MAX_NAME = 40
    private const val MAX_MARKS = 2
    private const val MIN_LIGHT = 0.5f

    private val palette = intArrayOf(0xFF6B6B, 0x5CA8FF, 0x4FD07A, 0xF0883E, 0x9ACD32, 0xFF7F50, 0x2FBF9F, 0xDAA520, 0xE07AD0, 0x5F9EA0, 0xB48CFF)

    private val bots = setOf(
        "nightbot", "streamelements", "streamlabs", "moobot", "fossabot", "wizebot", "botrixoficial", "sery_bot", "soundalerts",
        "streamstickers", "kofistreambot", "tangiabot", "blerp", "own3d", "botisimo", "coebot", "deepbot", "phantombot", "pokemoncommunitygame"
    )

    private val sections = setOf("popout", "moderator", "embed", "u")

    /** An id becomes part of a link and a file name, so nothing else may be in it. */
    private val emoteId = Regex("[A-Za-z0-9_]{1,80}")
    private val room = Regex("[0-9]{1,20}")
    private val channel = Regex("[a-z0-9_]{1,25}")

    /** The channel name in lower case from a name, `@name` or a link. Null when there is none. */
    fun channel(text: String): String? {
        val typed = text.trim().lowercase()
        val name = if (HOST !in typed) typed.removePrefix("@").removePrefix("#")
        else typed.substringAfter(HOST).split('/', '?', '#').firstOrNull { it.isNotEmpty() && it !in sections }.orEmpty()
        return name.takeIf(channel::matches)
    }

    fun room(id: String): Boolean = room.matches(id)

    /** Null for everything the chat does not need. A message of invisible characters only has nothing left to show, so it is null too. */
    fun parse(line: String): TwitchEvent? {
        var rest = line
        var tags = emptyMap<String, String>()
        if (rest.startsWith('@')) {
            tags = tags(rest.substring(1).substringBefore(' '))
            rest = rest.substringAfter(' ', "").trimStart()
        }
        var login = ""
        if (rest.startsWith(':')) {
            login = rest.substring(1).substringBefore(' ').substringBefore('!')
            rest = rest.substringAfter(' ', "").trimStart()
        }
        val text = if (rest.startsWith(':')) rest.substring(1) else rest.substringAfter(" :", "")
        return when (rest.substringBefore(' ')) {
            "PRIVMSG" -> message(tags, login, text).takeIf { it.parts.isNotEmpty() }?.let(TwitchEvent::Said)
            "USERNOTICE" -> event(tags, text)?.let(TwitchEvent::Said)
            "CLEARMSG" -> tags["target-msg-id"]?.takeIf { it.isNotEmpty() }?.let(TwitchEvent::Deleted)
            "CLEARCHAT" -> if (text.isEmpty()) TwitchEvent.Cleared(null) else tags["target-user-id"]?.let(TwitchEvent::Cleared)
            "NOTICE" -> TwitchEvent.Notice(tags["msg-id"].orEmpty(), clean(text))
            "ROOMSTATE" -> TwitchEvent.Joined(tags["room-id"].orEmpty())
            "RECONNECT" -> TwitchEvent.Reconnect
            "PING" -> TwitchEvent.Ping(text)
            else -> null
        }
    }

    private fun tags(source: String): Map<String, String> {
        val result = HashMap<String, String>()
        for (tag in source.split(';')) result[tag.substringBefore('=')] = unescape(tag.substringAfter('=', ""))
        return result
    }

    /** Tags cannot hold spaces, semicolons and line breaks, so the server writes them with a backslash. */
    private fun unescape(value: String): String {
        if ('\\' !in value) return value
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i++]
            if (c != '\\') out.append(c)
            else if (i < value.length) when (val next = value[i++]) {
                's', 'r', 'n' -> out.append(' ')
                ':' -> out.append(';')
                else -> out.append(next)
            }
        }
        return out.toString()
    }

    private fun message(tags: Map<String, String>, login: String, text: String): TwitchMessage {
        val action = text.startsWith(ACTION)
        val body = if (action) text.substring(ACTION.length).removeSuffix("\u0001") else text
        val badges = tags["badges"].orEmpty().split(',').map { it.substringBefore('/') }
        return TwitchMessage(
            tags["id"].orEmpty(), tags["user-id"].orEmpty(), name(tags, login), color(tags["color"], login), badges(badges),
            parts(body, tags["emotes"].orEmpty()), action, bot = "bot-badge" in badges || login in bots, guest = guest(tags)
        )
    }

    /**
     * A new sub, gift or raid with the text Twitch wrote for it, followed by what the user said. An announcement is a normal message.
     * Gifts that belong to a bundle are left out, because the bundle has its own line. In a shared chat the type stands in another tag.
     */
    private fun event(tags: Map<String, String>, text: String): TwitchMessage? {
        val login = tags["login"].orEmpty()
        val title = clean(tags["system-msg"].orEmpty()).trim()
        if (title.isEmpty()) return if (text.isEmpty()) null else message(tags, login, text)
        val type = if (tags["msg-id"] == "sharedchatnotice") tags["source-msg-id"] else tags["msg-id"]
        if (type == "subgift" && !tags["msg-param-community-gift-id"].isNullOrEmpty()) return null
        val said = if (text.isEmpty()) emptyList() else listOf(TwitchPart(" ")) + parts(text, tags["emotes"].orEmpty())
        return TwitchMessage(tags["id"].orEmpty(), tags["user-id"].orEmpty(), name(tags, login), color(tags["color"], login), emptyList(),
            listOf(TwitchPart(title)) + said, event = true, guest = guest(tags))
    }

    /** In a shared chat every message names the channel it was written in, also the own one. */
    private fun guest(tags: Map<String, String>) = tags["source-room-id"]?.takeIf { it != tags["room-id"] && room(it) }

    private fun name(tags: Map<String, String>, login: String) =
        clean(tags["display-name"].orEmpty()).trim().take(MAX_NAME).ifEmpty { login.take(MAX_NAME) }

    /** A lead moderator and a founder carry their own badge in place of the usual one. */
    private fun badges(names: List<String>): List<Badge> {
        if (names.size == 1 && names[0].isEmpty()) return emptyList()
        return Badge.entries.filter {
            it.key in names || it == Badge.MODERATOR && "lead_moderator" in names || it == Badge.SUBSCRIBER && "founder" in names
        }
    }

    /** The color the user picked as `#rrggbb` in [tag]. Without one the account always gets the same color of the [palette]. */
    private fun color(tag: String?, login: String): Int {
        val own = tag?.takeIf { it.length == 7 && it[0] == '#' }?.substring(1)?.toIntOrNull(16)
        return readable(own ?: palette[Math.floorMod(login.hashCode(), palette.size)])
    }

    /** Mixes white into a dark color until it is light enough for a dark panel. */
    fun readable(rgb: Int): Int {
        val r = rgb shr 16 and 255
        val g = rgb shr 8 and 255
        val b = rgb and 255
        val light = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        if (light >= MIN_LIGHT) return rgb
        val mix = (MIN_LIGHT - light) / (1f - light)
        fun lift(value: Int) = (value + (255 - value) * mix).toInt().coerceIn(0, 255)
        return lift(r) shl 16 or (lift(g) shl 8) or lift(b)
    }

    /**
     * Cuts a message at its emotes. Empty when nothing visible is left.
     * @param emotes The ids with their ranges like `25:0-4,12-16/1902:6-10`. They count whole characters, so an emoji is one. A range that
     * does not fit the text is skipped.
     */
    fun parts(text: String, emotes: String): List<TwitchPart> {
        val ranges = ArrayList<Pair<IntRange, String>>()
        if (emotes.isNotEmpty()) for (entry in emotes.split('/')) {
            val id = entry.substringBefore(':')
            if (!emoteId.matches(id)) continue
            for (range in entry.substringAfter(':', "").split(',')) {
                val from = range.substringBefore('-').toIntOrNull() ?: continue
                val to = range.substringAfter('-', "").toIntOrNull() ?: continue
                ranges += from..to to id
            }
        }
        if (ranges.isEmpty()) return plain(text)
        ranges.sortBy { it.first.first }
        val points = text.codePoints().toArray()
        val result = ArrayList<TwitchPart>()
        var at = 0
        for ((range, id) in ranges) {
            if (range.first < at || range.last < range.first || range.last >= points.size) continue
            result += plain(String(points, at, range.first - at))
            result += TwitchPart(clean(String(points, range.first, range.last - range.first + 1)), id)
            at = range.last + 1
        }
        return result + plain(String(points, at, points.size - at))
    }

    private fun plain(text: String): List<TwitchPart> = clean(text).let { if (it.isEmpty()) emptyList() else listOf(TwitchPart(it)) }

    /**
     * Viewers write these texts, so nothing in them may act on the game. It drops section codes, line breaks, invisible and direction
     * characters and the private characters Hypixel draws its icons with. Stacked accents are limited because they would cover other lines.
     */
    fun clean(text: String): String {
        val out = StringBuilder(text.length)
        var marks = 0
        text.codePoints().forEach { code ->
            when (Character.getType(code).toByte()) {
                Character.CONTROL, Character.FORMAT, Character.PRIVATE_USE, Character.SURROGATE, Character.UNASSIGNED,
                Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR -> Unit
                Character.NON_SPACING_MARK, Character.ENCLOSING_MARK -> if (marks++ < MAX_MARKS) out.appendCodePoint(code)
                else -> {
                    marks = 0
                    if (code != '\u00a7'.code) out.appendCodePoint(code)
                }
            }
        }
        return out.toString()
    }
}
