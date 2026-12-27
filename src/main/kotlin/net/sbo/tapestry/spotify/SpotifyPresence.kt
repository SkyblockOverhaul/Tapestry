package net.sbo.tapestry.spotify

/**
 * Decides when the element shows. It comes with a song and goes when the music stops for a moment, so the short gap between two songs never
 * makes it blink.
 */
internal class SpotifyPresence {
    enum class Phase { GONE, COMING, SHOWN, LEAVING }

    var phase = Phase.GONE
        private set
    private var since = 0L
    private var unwantedAt = 0L
    private var wokenAt = 0L

    /** A new song or a key brings the element back when it only shows for a while. */
    fun wake(now: Long) {
        wokenAt = now
    }

    /**
     * True when the phase changed. [wanted] tells whether there is something to show at all, [stay] is the time in milliseconds it shows
     * after [wake] or null for always, and [hold] keeps it without that limit.
     */
    fun update(now: Long, wanted: Boolean, stay: Long?, hold: Boolean, fades: Boolean): Boolean {
        if (wanted) unwantedAt = 0L else if (unwantedAt == 0L) unwantedAt = now
        val steady = wanted || phase != Phase.GONE && now - unwantedAt < GRACE_MS
        val show = steady && (hold || stay == null || now - wokenAt < stay)
        val next = when (phase) {
            Phase.GONE -> if (show) Phase.COMING else phase
            Phase.COMING -> if (!show) Phase.LEAVING else if (now - since > MOVE_MS) Phase.SHOWN else phase
            Phase.SHOWN -> if (show) phase else Phase.LEAVING
            Phase.LEAVING -> if (show) Phase.COMING else if (now - since >= MOVE_MS || !fades) Phase.GONE else phase
        }
        if (next == phase) return false
        phase = next
        since = now
        return true
    }

    fun reset() {
        phase = Phase.GONE
        unwantedAt = 0L
        wokenAt = 0L
    }

    companion object {
        const val MOVE_MS = 350L
        private const val GRACE_MS = 1500L
    }
}
