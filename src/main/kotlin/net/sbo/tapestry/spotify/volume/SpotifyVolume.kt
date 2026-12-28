package net.sbo.tapestry.spotify.volume

/**
 * The volume the element shows. An own change counts at once, because the system needs a moment to tell the new one.
 *
 * @param send Gives a new volume to the system.
 */
internal class SpotifyVolume(private val send: (Int) -> Unit) {
    /** In percent, or null while there is no volume to change. */
    var level: Int? = null
        private set
    private var changedAt = Long.MIN_VALUE / 2
    private var before = DEFAULT

    /** Takes over the volume of the system. True when another one shows now. */
    fun follow(now: Long, system: Int?): Boolean {
        if (system != null && now - changedAt < OWN_MS || system == level) return false
        level = system
        return true
    }

    /** True for a short time after a change, so the element can show the number. */
    fun fresh(now: Long) = now - changedAt < FRESH_MS

    fun set(now: Long, next: Int) {
        val current = level ?: return
        changedAt = now
        val value = next.coerceIn(0, 100)
        if (value == current) return
        level = value
        send(value)
    }

    fun step(now: Long, by: Int) {
        level?.let { set(now, it + by) }
    }

    /** Silent and back to the volume from before. */
    fun mute(now: Long) {
        val current = level ?: return
        if (current > 0) before = current
        set(now, if (current > 0) 0 else before)
    }

    companion object {
        const val STEP = 5
        private const val DEFAULT = 50
        private const val OWN_MS = 1500L
        private const val FRESH_MS = 1500L
    }
}
