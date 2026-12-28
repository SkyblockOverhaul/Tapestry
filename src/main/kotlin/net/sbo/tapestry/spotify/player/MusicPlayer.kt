package net.sbo.tapestry.spotify.player

/** The way to Spotify on one system. It belongs to the thread that created it. */
internal interface MusicPlayer : AutoCloseable {
    val mixer: MusicMixer

    /**
     * Null while Spotify is closed or has no song.
     * @param cover Gives the file name of the picture for a song. It gets the function that loads the picture, which is only needed for a new one.
     */
    fun read(cover: (Track, () -> ByteArray?) -> String?): Playback?

    /** The volume actions do nothing here, they go to the [mixer]. */
    fun send(action: SpotifyAction)

    companion object {
        const val SEEK_MS = 10_000L
        private const val MAX_TEXT = 200

        /** Names from outside without control characters and never too long. */
        fun track(title: String, artist: String, album: String) = Track(clean(title), clean(artist), clean(album))

        private fun clean(text: String) = text.filter { it != '\u00a7' && !it.isISOControl() }.trim().take(MAX_TEXT)
    }
}
