package net.sbo.tapestry.spotify.linux

import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import net.sbo.tapestry.io.Web
import net.sbo.tapestry.spotify.debug.SpotifyDebug
import net.sbo.tapestry.spotify.player.MusicPlayer
import net.sbo.tapestry.spotify.player.Playback
import net.sbo.tapestry.spotify.player.SpotifyAction
import net.sbo.tapestry.spotify.player.Track
import net.sbo.tapestry.time.GameClock

/**
 * Spotify on Linux through MPRIS, which every Linux desktop uses for its media keys. It works for the normal package, Flatpak and Snap.
 * @param app How the name of the player starts on the bus. Some packages add a number behind it.
 */
internal class MprisPlayer(private val app: String = "spotify") : MusicPlayer {
    private val bus = DBus()
    override val mixer = PulseMixer(app)
    private var target: String? = null
    private var last: Playback? = null
    private var pictureLink: String? = null
    private var picture: CompletableFuture<ByteArray?>? = null
    private var pictureAt = 0L

    /** The name stays while Spotify runs. A closed one gives an error, then the next look searches again. */
    private fun find(): String? = target ?: players().firstOrNull { it.startsWith(PLAYERS + app, true) }?.also { target = it }

    private fun players(): List<String> {
        val names = (bus.call(DBus.BUS, "/org/freedesktop/DBus", DBus.BUS, "ListNames").first() as List<*>).map { it.toString() }.filter { it.startsWith(PLAYERS) }
        SpotifyDebug.state("Players on the bus") { "$names" }
        return names
    }

    private fun properties(): Map<*, *>? {
        val name = find() ?: return null
        return try {
            bus.call(name, PATH, PROPERTIES, "GetAll", "s") { text(PLAYER) }.first() as Map<*, *>
        } catch (error: DBusException) {
            SpotifyDebug.note { "The player is gone: " + SpotifyDebug.describe(error) }
            target = null
            null
        }
    }

    override fun read(cover: (Track, () -> ByteArray?) -> String?): Playback? {
        val found = properties() ?: return null
        SpotifyDebug.state("Player values") { SpotifyDebug.describe(found - "Position") }
        SpotifyDebug.state("Type of the position") { found["Position"]?.javaClass?.simpleName ?: "nothing" }
        val song = found["Metadata"] as? Map<*, *> ?: return null
        val artists = (song["xesam:artist"] as? List<*>).orEmpty().joinToString(", ")
        val track = MusicPlayer.track(song["xesam:title"].toText(), artists, song["xesam:album"].toText())
        if (track.title.isEmpty()) return null
        val now = GameClock.now()
        val playing = found["PlaybackStatus"] == "Playing"
        val duration = song["mpris:length"].micros()
        val raw = found["Position"].micros()
        val before = last
        val position = if (raw == 0L && playing && track.same(before?.track)) before?.position(now) ?: 0L else raw
        return Playback(track.copy(cover = cover(track) { picture(song["mpris:artUrl"].toText()) }), playing, position, duration, now).also { last = it }
    }

    private fun Any?.toText() = (this as? String).orEmpty()

    private fun Any?.micros() = ((this as? Number)?.toLong() ?: 0L).coerceAtLeast(0L) / 1000L

    /** Linux only gets a link to the picture. It waits a short moment for it, otherwise a later look takes it. */
    private fun picture(url: String): ByteArray? {
        val link = pictureLink(url)
        SpotifyDebug.state("Cover link") { "\"$url\", used as $link" }
        if (link == null) return null
        if (link != pictureLink || picture?.isCompletedExceptionally == true || refused()) {
            pictureLink = link
            pictureAt = GameClock.now()
            picture = Web.bytes(link)
                .thenApply {
                    SpotifyDebug.note { "Cover download: status ${it.statusCode()}, ${it.body().size} bytes" }
                    it.body().takeIf { bytes -> it.statusCode() == 200 && bytes.size in 1..MAX_PICTURE }
                }
        }
        return try {
            picture?.get(PICTURE_MS, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            null
        } catch (error: ExecutionException) {
            SpotifyDebug.state("Cover download failed") { SpotifyDebug.describe(error) }
            null
        }
    }

    /** True when the server answered without a picture and enough time went by to ask again. */
    private fun refused(): Boolean {
        val answer = picture ?: return false
        return answer.isDone && !answer.isCompletedExceptionally && answer.join() == null && GameClock.now() - pictureAt >= RETRY_MS
    }

    override fun send(action: SpotifyAction) {
        val name = find() ?: return
        when (action) {
            SpotifyAction.TOGGLE -> bus.call(name, PATH, PLAYER, "PlayPause")
            SpotifyAction.NEXT -> bus.call(name, PATH, PLAYER, "Next")
            SpotifyAction.PREVIOUS -> bus.call(name, PATH, PLAYER, "Previous")
            SpotifyAction.FORWARD -> bus.call(name, PATH, PLAYER, "Seek", "x") { long(MusicPlayer.SEEK_MS * 1000L) }
            SpotifyAction.BACK -> bus.call(name, PATH, PLAYER, "Seek", "x") { long(-MusicPlayer.SEEK_MS * 1000L) }
            SpotifyAction.SHUFFLE -> {
                val on = properties()?.get("Shuffle") == true
                set(name, "Shuffle", "b") { int(if (on) 0 else 1) }
            }
            SpotifyAction.REPEAT -> {
                val next = when (properties()?.get("LoopStatus")) { "None" -> "Playlist"; "Playlist" -> "Track"; else -> "None" }
                set(name, "LoopStatus", "s") { text(next) }
            }
            SpotifyAction.LOUDER, SpotifyAction.QUIETER, SpotifyAction.MUTE -> Unit
        }
    }

    private fun set(name: String, property: String, type: String, value: DBusWriter.() -> Unit) {
        bus.call(name, PATH, PROPERTIES, "Set", "ssv") {
            text(PLAYER)
            text(property)
            signature(type)
            value()
        }
    }

    override fun close() = bus.close()

    companion object {
        private const val PLAYERS = "org.mpris.MediaPlayer2."
        private const val PATH = "/org/mpris/MediaPlayer2"
        private const val PLAYER = "org.mpris.MediaPlayer2.Player"
        private const val PROPERTIES = "org.freedesktop.DBus.Properties"
        private const val PICTURE_MS = 700L
        private const val RETRY_MS = 30_000L
        private const val MAX_PICTURE = 8 * 1024 * 1024
        private val picturePattern = Regex("""https?://(?:i\.scdn\.co|open\.spotify\.com)/image/([0-9a-zA-Z]{10,80})""")

        /** Only the picture server of Spotify, so another program on the bus cannot make the game open any link. */
        fun pictureLink(url: String): String? = picturePattern.matchEntire(url)?.let { "https://i.scdn.co/image/" + it.groupValues[1] }
    }
}
