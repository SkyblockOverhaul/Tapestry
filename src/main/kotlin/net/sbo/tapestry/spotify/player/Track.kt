package net.sbo.tapestry.spotify.player

internal data class Track(val title: String, val artist: String, val album: String, val cover: String? = null) {
    fun same(other: Track?) = other != null && title == other.title && artist == other.artist && album == other.album
}
