package net.sbo.tapestry.spotify.debug

import java.util.Locale

/**
 * Records what happens between Tapestry and Spotify, for a report a player can send. While it is off nothing is built or kept.
 * Notes come from the client thread and from the thread of the player.
 */
internal object SpotifyDebug {
    private const val MAX_LINES = 600

    /** How many lines of the start stay when the record gets too long. The connection stands there. */
    private const val KEPT = 100

    @Volatile
    var on = false
        private set
    private val lines = ArrayList<String>()
    private val states = HashMap<String, String>()
    private val tried = LinkedHashMap<String, String>()
    private var startedAt = 0L

    /** What was recorded. [tried] has the last result of every action by its title. */
    class Record(val lines: List<String>, val tried: Map<String, String>)

    @Synchronized
    fun start() {
        lines.clear()
        states.clear()
        tried.clear()
        startedAt = System.nanoTime()
        on = true
    }

    @Synchronized
    fun finish(): Record {
        on = false
        return Record(lines.toList(), tried.toMap())
    }

    inline fun note(text: () -> String) {
        if (on) add(text())
    }

    /** Like [note], but only when the text differs from the last one with this name. For values that are read again and again. */
    inline fun state(name: String, text: () -> String) {
        if (on) change(name, text())
    }

    @Synchronized
    fun add(text: String) {
        if (lines.size >= MAX_LINES) lines.removeAt(KEPT)
        lines += "%7.2f  %s".format(Locale.ROOT, (System.nanoTime() - startedAt) / 1e9, text)
    }

    @Synchronized
    fun change(name: String, text: String) {
        if (states.put(name, text) != text) add("$name: $text")
    }

    @Synchronized
    fun result(action: String, text: String) {
        if (!on) return
        tried[action] = text
        add("$action: $text")
    }

    /** The error and its causes in one line. */
    fun describe(error: Throwable) = generateSequence(error) { it.cause }.take(4).joinToString(" <- ") { "${it.javaClass.simpleName}: ${it.message}" }

    /** A value of the player together with its type, because players differ in the types they send. */
    fun describe(value: Any?): String = when (value) {
        null -> "nothing"
        is Map<*, *> -> value.entries.joinToString(", ", "{", "}") { "${it.key}=${describe(it.value)}" }
        is List<*> -> value.joinToString(", ", "[", "]") { describe(it) }
        is String -> "\"$value\""
        else -> "$value (${value.javaClass.simpleName})"
    }
}
