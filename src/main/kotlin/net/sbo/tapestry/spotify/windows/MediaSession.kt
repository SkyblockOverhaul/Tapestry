package net.sbo.tapestry.spotify.windows

import java.time.Instant
import net.sbo.tapestry.spotify.player.MusicPlayer
import net.sbo.tapestry.spotify.player.Playback
import net.sbo.tapestry.spotify.player.SpotifyAction
import net.sbo.tapestry.spotify.player.Track
import net.sbo.tapestry.time.GameClock

/**
 * What Windows knows about the music of one app, the same as in the volume popup. So there is no login and it works with a free account.
 *
 * @param app A part of the app id. Spotify has a different one from its website and from the Microsoft Store.
 */
internal class MediaSession(private val app: String = "spotify") : MusicPlayer {
    private val manager = open()
    override val mixer = WindowsMixer(app)
    private var played = true
    private var resumedAt = 0L

    private var jumpUpdate = -1L
    private var jumpTarget = 0L
    private var jumpedAt = 0L

    private fun open(): ComObject {
        WinRt.enter()
        try {
            return WinRt.factory(MANAGER, MANAGER_STATICS).use { factory -> factory.get(REQUEST).use { it.await().get(RESULTS) } }
        } catch (error: Exception) {
            WinRt.leave()
            throw error
        }
    }

    private fun <T> session(use: (ComObject) -> T): T? = manager.get(SESSIONS).use { list ->
        for (i in 0 until list.int(LIST_SIZE)) list.get(LIST_ITEM, i).use { if (it.text(APP_ID).contains(app, true)) return use(it) }
        null
    }

    override fun read(cover: (Track, () -> ByteArray?) -> String?): Playback? = session { session ->
        val track = (properties(session) ?: return@session null).use { song ->
            val track = MusicPlayer.track(song.text(TITLE), song.text(ARTIST), song.text(ALBUM))
            if (track.title.isEmpty()) return@session null
            track.copy(cover = cover(track) { picture(song) })
        }
        val info = session.get(PLAYBACK)
        val playing = info.use { it.int(STATUS) == PLAYING }
        if (playing && !played) resumedAt = GameClock.now()
        played = playing
        session.get(TIMELINE).use { times ->
            val duration = times.long(END) / TICKS
            Playback(track, playing, position(times, playing).coerceIn(0L, duration.coerceAtLeast(0L)), duration, GameClock.now())
        }
    }

    /** An app that just started has a session but no song yet, then Windows answers with an error. */
    private fun properties(session: ComObject): ComObject? = try {
        session.get(PROPERTIES).use { it.await().get(RESULTS) }
    } catch (_: WinRtException) {
        null
    }

    /**
     * Spotify tells the position only now and then, so the time since then comes on top. Right after a jump it still tells the old one,
     * then the target of the jump counts. Right after a pause it can still tell the time from before it, so the pause itself never counts.
     */
    private fun position(times: ComObject, playing: Boolean): Long {
        val updated = times.long(UPDATED)
        val sinceJump = GameClock.now() - jumpedAt
        if (updated == jumpUpdate && sinceJump < JUMP_MS) return jumpTarget + if (playing) sinceJump else 0L
        val position = times.long(POSITION) / TICKS
        if (!playing || updated == 0L) return position
        val age = (Instant.now().toEpochMilli() - (updated / TICKS - EPOCH_MS)).coerceAtLeast(0L)
        return position + if (resumedAt == 0L) age else minOf(age, GameClock.now() - resumedAt + LOOK_MS)
    }

    private fun picture(song: ComObject): ByteArray? {
        val reference = song.find(THUMBNAIL) ?: return null
        val content = reference.use { it.get(OPEN_READ).use { open -> open.await().get(RESULTS) } }
        content.use {
            it.cast(RANDOM_ACCESS_STREAM).use { stream ->
                val size = stream.long(STREAM_SIZE)
                if (size !in 1..MAX_PICTURE) return null
                val buffer = WinRt.factory(BUFFER, BUFFER_FACTORY).use { factory -> factory.get(BUFFER_CREATE, size.toInt()) }
                buffer.use {
                    val filled = stream.get(INPUT_AT, 0L).use { input -> input.get(READ, buffer.raw, size.toInt(), 0).use { read -> read.await().get(READ_RESULTS) } }
                    filled.use { return filled.cast(BYTE_ACCESS).use { bytes -> bytes.bytes(BYTES, filled.int(BUFFER_LENGTH)) } }
                }
            }
        }
    }

    override fun send(action: SpotifyAction) {
        session { session ->
            when (action) {
                SpotifyAction.TOGGLE -> session.run(TOGGLE)
                SpotifyAction.NEXT -> session.run(NEXT)
                SpotifyAction.PREVIOUS -> session.run(PREVIOUS)
                SpotifyAction.FORWARD -> seek(session, MusicPlayer.SEEK_MS)
                SpotifyAction.BACK -> seek(session, -MusicPlayer.SEEK_MS)
                SpotifyAction.SHUFFLE -> {
                    val on = session.get(PLAYBACK).use { info -> info.find(SHUFFLED)?.use { it.flag(VALUE) } == true }
                    session.run(SHUFFLE, (if (on) 0 else 1).toByte())
                }
                SpotifyAction.REPEAT -> {
                    val mode = session.get(PLAYBACK).use { info -> info.find(REPEATED)?.use { it.int(VALUE) } } ?: REPEAT_OFF
                    session.run(REPEAT, if (mode == REPEAT_OFF) REPEAT_LIST else if (mode == REPEAT_LIST) REPEAT_SONG else REPEAT_OFF)
                }
                SpotifyAction.LOUDER, SpotifyAction.QUIETER, SpotifyAction.MUTE -> Unit
            }
        }
    }

    private fun seek(session: ComObject, by: Long) = session.get(TIMELINE).use { times ->
        val end = times.long(END) / TICKS
        if (end <= 0L) return@use
        val target = (position(times, session.get(PLAYBACK).use { it.int(STATUS) == PLAYING }) + by).coerceIn(0L, end)
        session.run(SEEK, target * TICKS)
        jumpUpdate = times.long(UPDATED)
        jumpTarget = target
        jumpedAt = GameClock.now()
    }

    private fun ComObject.run(slot: Int, vararg args: Any?) {
        get(slot, *args).use { it.await() }
    }

    override fun close() {
        manager.close()
        WinRt.leave()
    }

    /** The ids and slots come from the metadata Windows ships in `System32/WinMetadata`. They never change for an existing interface. */
    private companion object {
        const val MANAGER = "Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager"
        const val MANAGER_STATICS = "2050c4ee-11a0-57de-aed7-c97c70338245"
        const val BUFFER = "Windows.Storage.Streams.Buffer"
        const val BUFFER_FACTORY = "71af914d-c10f-484b-bc50-14bc623b3a27"
        const val RANDOM_ACCESS_STREAM = "905a0fe1-bc53-11df-8c49-001e4fc686da"
        const val BYTE_ACCESS = "905a0fef-bc53-11df-8c49-001e4fc686da"

        const val REQUEST = 6
        const val RESULTS = 8
        const val SESSIONS = 7
        const val LIST_ITEM = 6
        const val LIST_SIZE = 7

        const val APP_ID = 6
        const val PROPERTIES = 7
        const val TIMELINE = 8
        const val PLAYBACK = 9
        const val NEXT = 16
        const val PREVIOUS = 17
        const val TOGGLE = 20
        const val REPEAT = 21
        const val SHUFFLE = 23
        const val SEEK = 24

        const val TITLE = 6
        const val ARTIST = 9
        const val ALBUM = 10
        const val THUMBNAIL = 15

        const val END = 7
        const val POSITION = 10
        const val UPDATED = 11

        const val STATUS = 7
        const val REPEATED = 9
        const val SHUFFLED = 11
        const val VALUE = 6
        const val PLAYING = 4

        const val OPEN_READ = 6
        const val STREAM_SIZE = 6
        const val INPUT_AT = 8
        const val READ = 6
        const val READ_RESULTS = 10
        const val BUFFER_CREATE = 6
        const val BUFFER_LENGTH = 7
        const val BYTES = 3

        const val REPEAT_OFF = 0
        const val REPEAT_SONG = 1
        const val REPEAT_LIST = 2

        const val TICKS = 10_000L
        const val EPOCH_MS = 11_644_473_600_000L
        const val JUMP_MS = 5000L

        /** The time between two looks. A song can play that long before it is noticed. */
        const val LOOK_MS = 1000L
        const val MAX_PICTURE = 8L * 1024 * 1024
    }
}
