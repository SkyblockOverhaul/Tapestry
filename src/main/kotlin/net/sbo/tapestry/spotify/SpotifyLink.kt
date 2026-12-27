package net.sbo.tapestry.spotify

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.spotify.linux.MprisPlayer
import net.sbo.tapestry.spotify.windows.MediaSession

/**
 * Follows Spotify on an own thread while the feature is on. It looks once per second, and right after a key sent something.
 * The client thread only reads [playback].
 */
internal object SpotifyLink {
    private const val LOOK_MS = 1000L
    private const val SOON_MS = 200L
    private const val SOON_LOOKS = 4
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
        worker = Worker().also { Thread.ofPlatform().daemon().name("Tapestry Spotify").start(it) }
    }

    fun stop() {
        worker?.running = false
        worker = null
        playback = null
        volume = null
    }

    fun send(action: SpotifyAction) {
        worker?.tasks?.offer { it.send(action) }
    }

    /** While a slider moves only the newest value counts. */
    fun setVolume(level: Int) {
        val worker = worker ?: return
        if (worker.level.getAndSet(level) < 0) worker.tasks.offer { it.mixer.set(worker.level.getAndSet(-1)) }
    }

    private class Worker : Runnable {
        val tasks = LinkedBlockingQueue<(MusicPlayer) -> Unit>(10)

        /** The volume that still has to be set, or -1. */
        val level = AtomicInteger(-1)

        @Volatile
        var running = true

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
            show(null, null)
            failed = true
        }

        private fun follow(session: MusicPlayer) {
            val covers = SpotifyCovers()
            var soon = 0
            while (running) {
                show(session.read(covers::of), level(session))
                failed = false
                val task = tasks.poll(if (soon-- > 0) SOON_MS else LOOK_MS, TimeUnit.MILLISECONDS) ?: continue
                attempt { task(session) }
                soon = SOON_LOOKS
            }
        }

        /** Spotify refuses some actions, like a skip during an ad. That is no reason to connect again. */
        private fun <T> attempt(action: () -> T): T? = try {
            action()
        } catch (error: Exception) {
            logger.debug("Spotify did not take an action", error)
            null
        }

        /** The song still shows when the sound system does not answer. */
        private fun level(session: MusicPlayer) = attempt { session.mixer.read() }

        private fun show(next: Playback?, level: Int?) {
            if (!running) return
            playback = next
            volume = level
        }
    }
}
