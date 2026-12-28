package net.sbo.tapestry.spotify.view

/**
 * Decides when to look for the cover of a song again. Right after a song change Spotify can still have the old picture, or none until its
 * own download is done, so every look counts for a while. A picture can also come very late, so a missing one is never given up.
 */
internal class CoverLooks {
    private var since = 0L
    private var next = 0L

    fun start(now: Long) {
        since = now
        next = now
    }

    fun due(now: Long) = now >= next

    fun done(now: Long, found: Boolean) {
        next = now + if (now - since < FRESH_MS) 0L else if (found) FOUND_MS else MISSING_MS
    }

    private companion object {
        const val FRESH_MS = 10_000L
        const val MISSING_MS = 3000L
        const val FOUND_MS = 30_000L
    }
}
