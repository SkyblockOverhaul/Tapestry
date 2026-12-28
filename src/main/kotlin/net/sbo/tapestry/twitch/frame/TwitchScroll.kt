package net.sbo.tapestry.twitch.frame

import net.sbo.tapestry.twitch.message.TwitchMessage

/**
 * How far the Twitch frame is scrolled back. Scrolling up holds the chat at its newest message of that moment, so nothing moves while someone
 * reads. The messages that arrive meanwhile only count in [waiting].
 */
internal class TwitchScroll {
    var back = 0f
        private set

    private var until = 0L
    val held get() = back > 0f

    var waiting = 0
        private set

    /**
     * Returns true when something changed. Up is positive.
     * @param limit How many pixels of the messages do not fit into the frame.
     * @param newest Arrival of the newest message, see [TwitchMessage.at].
     */
    fun move(amount: Float, limit: Float, newest: Long): Boolean {
        val next = (back + amount).coerceIn(0f, limit.coerceAtLeast(0f))
        if (next == back) return false
        if (!held) until = newest
        back = next
        return true
    }

    fun reset() {
        back = 0f
        waiting = 0
    }

    /**
     * The held messages while it is scrolled back, else [all] itself. When moderators or the length of the history removed all held ones, the
     * chat runs on.
     */
    fun shown(all: List<TwitchMessage>): List<TwitchMessage> {
        if (held) {
            val kept = all.filter { it.at <= until }
            if (kept.isNotEmpty()) {
                waiting = all.size - kept.size
                return kept
            }
        }
        reset()
        return all
    }
}
