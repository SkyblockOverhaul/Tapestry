package net.sbo.tapestry.spotify.volume

import kotlin.math.abs

/**
 * Spotify puts its volume in the mixer of the system back when a song starts. This one remembers the volume the player chose in the game,
 * so it can be set again, and the one from before, for the end. A change from outside at any other time ends both.
 */
internal class VolumeKeeper {
    private var wanted: Int? = null
    private var seen: Int? = null
    private var before: Int? = null
    private var song: Any? = null
    private var playing = false
    private var startedAt = NEVER
    private var strayAt = NEVER

    fun chose(level: Int) {
        if (wanted == null) before = seen
        wanted = level
        strayAt = NEVER
    }

    /**
     * Runs after every look at Spotify.
     *
     * @param song Anything that differs for another song.
     * @param level The volume of the system, or null without one.
     * @return The volume to set again, or null when everything is fine.
     */
    fun look(now: Long, song: Any?, playing: Boolean, level: Int?): Int? {
        if (song != this.song || playing && !this.playing) startedAt = now
        this.song = song
        this.playing = playing
        if (level != null) seen = level
        val target = wanted ?: return null
        if (level == null) return null
        if (abs(level - target) <= ROUNDING) {
            strayAt = NEVER
            return null
        }
        if (now - startedAt < START_MS) return target
        if (strayAt == NEVER) strayAt = now
        else if (now - strayAt > STRAY_MS) wanted = null
        return null
    }

    /** The volume from before the first change in the game, or null when there is nothing to put back. */
    fun release(): Int? {
        val old = before.takeIf { wanted != null && it != wanted }
        wanted = null
        before = null
        return old
    }

    private companion object {
        const val NEVER = Long.MIN_VALUE / 2
        const val ROUNDING = 1

        /** Spotify needs a moment to change the volume after a song started. */
        const val START_MS = 4000L

        /** The volume can also change shortly before the system tells the new song. */
        const val STRAY_MS = 2500L
    }
}
