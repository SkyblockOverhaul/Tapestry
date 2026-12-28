package net.sbo.tapestry.spotify

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.spotify.debug.SpotifyDebug
import net.sbo.tapestry.spotify.debug.SpotifyReport
import net.sbo.tapestry.spotify.linux.MprisPlayer
import net.sbo.tapestry.spotify.player.MusicPlayer
import net.sbo.tapestry.spotify.player.Playback
import net.sbo.tapestry.spotify.player.SpotifyAction
import net.sbo.tapestry.spotify.view.SpotifyCovers
import net.sbo.tapestry.spotify.volume.VolumeKeeper
import net.sbo.tapestry.spotify.windows.MediaSession
import net.sbo.tapestry.time.GameClock

/**
 * Follows Spotify on an own thread while the feature is on. It looks once per second, and right after a key sent something.
 * The client thread only reads [playback].
 */
internal object SpotifyLink {
    private const val LOOK_MS = 1000L
    private const val SOON_MS = 200L
    private const val SOON_LOOKS = 4
    private const val CLOSE_MS = 1500L
    private const val RETRY_MS = 10_000L
    private val system = System.getProperty("os.name").lowercase()
    private val windows = system.startsWith("windows")
    val supported = windows || "linux" in system

    @Volatile
    var playback: Playback? = null
        private set

    /** The volume of Spotify in percent, or null without one. */
    @Volatile
    var volume: Int? = null
        private set

    @Volatile
    var failed = false
        private set

    private var worker: Worker? = null

    fun start() {
        if (worker != null || !supported) return
        worker = Worker().also { it.thread.start() }
    }

    /** The worker puts the volume back to the one from before the game changed it. */
    fun stop() {
        worker?.end()
        worker = null
        playback = null
        volume = null
    }

    /** Like [stop] for the end of the game, so it waits a moment for the volume. */
    fun close() {
        val thread = worker?.thread
        stop()
        thread?.join(CLOSE_MS)
    }

    fun send(action: SpotifyAction) {
        worker?.tasks?.offer(Task(action.title) { it.send(action) })
    }

    /** While a slider moves only the newest value counts. */
    fun setVolume(level: Int) {
        val worker = worker ?: return
        if (worker.level.getAndSet(level) < 0) worker.tasks.offer(Task(SpotifyReport.VOLUME) { worker.apply(it) })
    }

    /** The [name] is only for the debug report. */
    private class Task(val name: String, val run: (MusicPlayer) -> Unit)

    private class Worker : Runnable {
        val thread: Thread = Thread.ofPlatform().daemon().name("Tapestry Spotify").unstarted(this)
        val tasks = LinkedBlockingQueue<Task>(10)

        /** The volume that still has to be set, or -1. */
        val level = AtomicInteger(-1)
        private val keeper = VolumeKeeper()

        @Volatile
        var running = true

        /** The empty task only wakes the thread up. */
        fun end() {
            running = false
            tasks.offer(Task("Stop") {})
        }

        override fun run() {
            while (running) {
                try {
                    (if (windows) MediaSession() else MprisPlayer()).use(::follow)
                } catch (error: Exception) {
                    fail(error)
                    Thread.sleep(RETRY_MS)
                } catch (error: LinkageError) {
                    return fail(error)
                }
            }
        }

        /** The song goes away and the reason stands in the log once. */
        private fun fail(error: Throwable) {
            if (!failed) logger.warn("Cannot reach Spotify through the system", error)
            SpotifyDebug.note { "Connection failed: " + SpotifyDebug.describe(error) }
            show(null, null)
            failed = true
        }

        private fun follow(session: MusicPlayer) {
            SpotifyDebug.note { "Connected with " + session.javaClass.simpleName }
            val covers = SpotifyCovers()
            var soon = 0
            while (running) {
                val song = session.read(covers::of)
                show(song, kept(session, song, level(session)))
                failed = false
                val task = tasks.poll(if (soon-- > 0) SOON_MS else LOOK_MS, TimeUnit.MILLISECONDS) ?: continue
                val start = System.nanoTime()
                attempt(task.name) {
                    task.run(session)
                    SpotifyDebug.result(task.name, "ok in ${(System.nanoTime() - start) / 1_000_000} ms")
                }
                soon = SOON_LOOKS
            }
            keeper.release()?.let { attempt("Volume back") { session.mixer.set(it) } }
        }

        /** Spotify refuses some actions, like a skip during an ad. That is no reason to connect again. */
        private fun <T> attempt(name: String, action: () -> T): T? = try {
            action()
        } catch (error: Exception) {
            logger.debug("Spotify did not take: {}", name, error)
            SpotifyDebug.result(name, "failed, " + SpotifyDebug.describe(error))
            null
        }

        fun apply(session: MusicPlayer) {
            val next = level.getAndSet(-1)
            keeper.chose(next)
            session.mixer.set(next)
        }

        /** Sets the volume of the player again after Spotify changed it for a new song. Returns the volume that counts now. */
        private fun kept(session: MusicPlayer, song: Playback?, level: Int?): Int? {
            val identity = song?.track?.let { Triple(it.title, it.artist, it.album) }
            val wanted = keeper.look(GameClock.now(), identity, song?.playing == true, level) ?: return level
            SpotifyDebug.note { "Spotify changed the volume to $level, back to $wanted" }
            return attempt("Keep volume") {
                session.mixer.set(wanted)
                wanted
            } ?: level
        }

        /** The song still shows when the sound system does not answer. */
        private fun level(session: MusicPlayer) = attempt("Read volume") { session.mixer.read() }

        private fun show(next: Playback?, level: Int?) {
            if (!running) return
            SpotifyDebug.state("Song") { next?.let { "${it.track}, playing ${it.playing}, ${it.duration} ms long" } ?: "none" }
            SpotifyDebug.state("Volume") { "$level" }
            playback = next
            volume = level
        }
    }
}
