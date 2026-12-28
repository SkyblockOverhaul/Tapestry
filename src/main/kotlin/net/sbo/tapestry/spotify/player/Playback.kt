package net.sbo.tapestry.spotify.player

/** One look at the player. [position] and [duration] are milliseconds, [at] is the game clock when the position was right. */
internal data class Playback(val track: Track, val playing: Boolean, val position: Long, val duration: Long, val at: Long) {
    fun position(now: Long) = if (playing) (position + now - at).coerceIn(0L, duration.coerceAtLeast(0L)) else position
}
