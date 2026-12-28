package net.sbo.tapestry.spotify.linux

import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import net.sbo.tapestry.spotify.debug.SpotifyDebug
import net.sbo.tapestry.spotify.player.MusicMixer
import net.sbo.tapestry.time.GameClock

/**
 * The volume of one app in PulseAudio or PipeWire. Spotify takes no volume through MPRIS, so this asks `pactl`, which belongs to both sound
 * systems. Without it there is no volume.
 *
 * @param app The name of the app, or the start of it.
 */
internal class PulseMixer(private val app: String) : MusicMixer {
    private var streams: List<Stream> = emptyList()
    private var lookAt = 0L
    private var missing = false
    private var told = false

    /** One sound the app plays. The [id] is only good for this sound. */
    data class Stream(val id: String, val level: Int)

    /** Starting a program costs more than a look at the player, so most calls give the last answer. */
    override fun read(): Int? {
        if (GameClock.now() >= lookAt) look()
        return streams.maxOfOrNull { it.level }
    }

    private fun look() {
        lookAt = GameClock.now() + LOOK_MS
        if (SpotifyDebug.on && !told) {
            told = true
            SpotifyDebug.note { "Sound system: " + run("info")?.lines()?.firstOrNull { it.startsWith("Server Name:") } }
        }
        val list = run("list", "sink-inputs")
        SpotifyDebug.state("Programs with sound") { list?.let(::programs) ?: "unknown" }
        streams = list?.let { parse(it, app) }.orEmpty()
    }

    override fun set(level: Int) {
        if (streams.isEmpty()) look()
        for (stream in streams) {
            run("set-sink-input-volume", stream.id, "$level%")
            if (level > 0) run("set-sink-input-mute", stream.id, "0")
        }
        streams = streams.map { it.copy(level = level) }
    }

    /** A program that hangs is stopped, else it would hold the thread of the player. */
    private fun run(vararg command: String): String? {
        if (missing) return null
        val process = try {
            ProcessBuilder(listOf("pactl") + command).redirectErrorStream(true).apply { environment()["LC_ALL"] = "C" }.start()
        } catch (error: IOException) {
            SpotifyDebug.note { "Cannot start pactl: " + SpotifyDebug.describe(error) }
            missing = true
            return null
        }
        CompletableFuture.delayedExecutor(WAIT_S, TimeUnit.SECONDS).execute(process::destroy)
        val answer = process.inputStream.bufferedReader().use { it.readText() }
        val code = process.waitFor()
        if (code != 0) SpotifyDebug.note { "pactl ${command.first()} ended with $code: ${answer.trim().take(200)}" }
        return answer.takeIf { code == 0 }
    }

    companion object {
        private const val LOOK_MS = 5000L
        private const val WAIT_S = 2L
        private val levelPattern = Regex("""(\d+)%""")
        private val names = listOf("application.name", "application.process.binary", "media.name")

        /** The names of all programs with sound, without the titles of what they play. */
        private fun programs(text: String) = text.lines().map { it.trim() }.filter { it.startsWith("application.name =") || it.startsWith("application.process.binary =") }
            .joinToString { it.substringAfter("= ") }

        /** Reads what `pactl list sink-inputs` writes: a block per sound with its volume and its properties. */
        fun parse(text: String, app: String): List<Stream> = text.split("Sink Input #").drop(1).mapNotNull { block ->
            val lines = block.lines().map { it.trim() }
            if (names.none { name -> lines.any { it.startsWith("$name = \"$app", true) } }) return@mapNotNull null
            val level = lines.firstOrNull { it.startsWith("Volume:") }?.let(levelPattern::find)?.groupValues?.get(1)?.toInt() ?: return@mapNotNull null
            Stream(lines.first(), if ("Mute: yes" in lines) 0 else level.coerceAtMost(100))
        }
    }
}
