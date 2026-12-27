package net.sbo.tapestry.sound

import java.io.IOException
import java.lang.invoke.MethodHandles
import java.lang.invoke.VarHandle
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.Semaphore
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.FloatControl
import javax.sound.sampled.Line
import javax.sound.sampled.LineEvent
import javax.sound.sampled.SourceDataLine
import javazoom.jl.player.JavaSoundAudioDevice
import javazoom.jl.player.Player
import kotlin.math.log10
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.library.LibraryFiles
import net.sbo.tapestry.library.TextureLibrary

/**
 * Plays the sound files of `config/tapestry/sounds`. It works like the sound handler of SBO with the same names, so both can share one library
 * later.
 * Reading and playing run on a few threads that end when nothing plays. When too much plays at once, a sound is left out.
 */
internal object SoundHandler {
    val SUPPORTED_EXTENSIONS = setOf("ogg", "mp3", "wav", "au", "aif", "aiff")

    const val DEFAULT_SOUND = "soft_pluck.wav"
    private const val THREADS = 2
    private const val MAX_QUEUED = 6
    private const val IDLE_SECONDS = 30L
    private const val MAX_PLAYBACKS = 4
    private const val SILENT = -80f
    val dir: Path by lazy { TapestryFiles.config("sounds") }
    private val playbacks = Semaphore(MAX_PLAYBACKS)
    private val broken = ConcurrentHashMap.newKeySet<Path>()
    private val executor = ThreadPoolExecutor(THREADS, THREADS, IDLE_SECONDS, TimeUnit.SECONDS, ArrayBlockingQueue(MAX_QUEUED), { task ->
        Thread(task, "tapestry-audio-thread").apply { isDaemon = true }
    }, ThreadPoolExecutor.AbortPolicy()).apply { allowCoreThreadTimeOut(true) }

    fun init() = executor.execute {
        try {
            Files.createDirectories(dir)
            val target = dir.resolve(DEFAULT_SOUND)
            if (Files.notExists(target)) javaClass.getResourceAsStream("/assets/tapestry/sounds/$DEFAULT_SOUND")?.use { Files.copy(it, target) }
        } catch (error: IOException) {
            logger.warn("Cannot prepare the Tapestry sound folder", error)
        }
    }

    fun openSoundFolder() = TextureLibrary.open(dir)

    fun supported(name: String): Boolean = LibraryFiles.extension(name) in SUPPORTED_EXTENSIONS

    fun getAvailableSoundsWithExt(): List<String> = LibraryFiles.list(dir, ::supported).map { it.fileName.toString() }

    /** Plays a sound of the folder without waiting for it. The [volume] goes from 0 to 1. The volume settings of Minecraft do not change it. */
    fun playCustomSound(sound: String, volume: Float) {
        if (volume > 0f && LibraryFiles.safe(sound)) play(dir.resolve(sound), volume.coerceAtMost(1f))
    }

    /** Plays any sound file without waiting for it. A missing or broken one is logged once and stays silent. */
    fun play(file: Path, volume: Float) {
        try {
            executor.execute {
                if (!playbacks.tryAcquire()) return@execute
                val released = AtomicBoolean()
                val release = { if (released.compareAndSet(false, true)) playbacks.release() }
                try {
                    if (file.toString().endsWith(".mp3", true)) playMp3(file, volume, release) else playClip(file, volume, release)
                } catch (error: Exception) {
                    release()
                    if (broken.add(file)) logger.warn("Cannot play the sound $file", error)
                }
            }
        } catch (_: RejectedExecutionException) {
            logger.debug("Too many sounds at once, left out {}", file)
        }
    }

    /** The clip loads the whole sound, plays on its own and closes at the end. */
    private fun playClip(file: Path, volume: Float, release: () -> Unit) {
        val clip = AudioSystem.getClip()
        try {
            AudioSystem.getAudioInputStream(file.toFile()).use { source -> decoded(source).use(clip::open) }
            setVolume(clip, volume)
            clip.addLineListener { event ->
                if (event.type == LineEvent.Type.STOP) {
                    event.line.close()
                    release()
                }
            }
            clip.start()
        } catch (error: Exception) {
            clip.close()
            throw error
        }
    }

    private fun decoded(source: AudioInputStream): AudioInputStream {
        val from = source.format
        if (from.encoding == AudioFormat.Encoding.PCM_SIGNED) return source
        val rate = from.sampleRate
        return AudioSystem.getAudioInputStream(AudioFormat(AudioFormat.Encoding.PCM_SIGNED, rate, 16, from.channels, from.channels * 2, rate, false), source)
    }

    private fun playMp3(file: Path, volume: Float, release: () -> Unit) {
        Files.newInputStream(file).buffered().use { input ->
            val player = Player(input, QuietDevice(volume))
            try {
                player.play()
            } finally {
                player.close()
                release()
            }
        }
    }

    private fun setVolume(line: Line, volume: Float) {
        if (!line.isControlSupported(FloatControl.Type.MASTER_GAIN)) return
        val gain = line.getControl(FloatControl.Type.MASTER_GAIN) as FloatControl
        val target = (20 * log10(volume)).coerceIn(maxOf(SILENT, gain.minimum), gain.maximum)
        if (gain.value != target) gain.value = target
    }

    /** The output of the MP3 player with a volume. The player opens its line late and keeps it private, so every write looks it up. */
    private class QuietDevice(private val volume: Float) : JavaSoundAudioDevice() {
        override fun writeImpl(samples: ShortArray, offs: Int, len: Int) {
            super.writeImpl(samples, offs, len)
            (SOURCE.get(this) as? SourceDataLine)?.let { setVolume(it, volume) }
        }
    }

    private val SOURCE: VarHandle by lazy {
        MethodHandles.privateLookupIn(JavaSoundAudioDevice::class.java, MethodHandles.lookup())
            .findVarHandle(JavaSoundAudioDevice::class.java, "source", SourceDataLine::class.java)
    }
}
