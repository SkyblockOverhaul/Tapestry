package net.sbo.tapestry.twitch.emote

import java.nio.file.Files
import java.nio.file.Path
import net.minecraft.client.Minecraft
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.Web
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.twitch.TwitchGuests
import net.sbo.tapestry.twitch.frame.TwitchFrame
import net.sbo.tapestry.twitch.message.TwitchPart
import net.sbo.weaveui.fabric.image.Images

/**
 * The pictures of the emotes. Each one loads once from the image server of Twitch or 7TV and stays in `.cache/tapestry/emotes`. Until it is
 * there the frame shows its name.
 * All state belongs to the client thread. Only the download and the file work run on other threads.
 */
internal object TwitchEmotes {
    private const val FOLDER = "tapestry-emotes"
    private const val HOST = "https://static-cdn.jtvnw.net/emoticons/v2/"
    private const val VARIANT = "/static/dark/2.0"
    private const val MAX_FILE_BYTES = 1024 * 1024
    private const val MAX_LOADING = 6
    private const val MAX_MEMORY = 64L * 1024 * 1024
    private const val STILL_BYTES = 56 * 56 * 4
    private const val MAX_FILES = 2000
    private val KINDS = listOf(".png", ".webp")
    private const val RETRY_MS = 60_000L
    private val dir: Path by lazy { TapestryFiles.cache("emotes") }

    private class Ready(val src: String, val bytes: Int)

    private val ready = LinkedHashMap<String, Ready>(64, 0.75f, true)
    private var memory = 0L
    private val stored = HashSet<String>()
    private val failed = HashMap<String, Long>()
    private val loading = HashSet<String>()

    /** Whether [scan] already found out which emotes are on disk. Nothing loads before [OPEN]. */
    private enum class Phase { NEW, SCANNING, OPEN }

    private var phase = Phase.NEW

    /**
     * The image source of an emote, or null while its picture is not there. Asking for it starts the download and the frame builds again when
     * it is done.
     * @param id The key of a [TwitchPart]: the emote id of Twitch, or the key of a [SevenTvEmote] or of a picture of [TwitchGuests].
     */
    fun src(id: String): String? {
        ready[id]?.let { return it.src }
        if (phase != Phase.OPEN) {
            if (phase == Phase.NEW) scan()
            return null
        }
        if (id in stored) return use(id)
        if (GameClock.now() >= failed.getOrDefault(id, 0L) && loading.size < MAX_LOADING && loading.add(id)) load(id)
        return null
    }

    private fun file(id: String) = id + if (id.startsWith(SevenTvEmote.PREFIX)) ".webp" else ".png"

    /** Moves a stored emote to the [ready] ones. The ones drawn longest ago have to go when they take too much memory. */
    private fun use(id: String): String {
        val next = Ready(Images.fileSrc(FOLDER, file(id)), SevenTv.bytes(id) ?: STILL_BYTES)
        ready[id] = next
        memory += next.bytes
        while (memory > MAX_MEMORY && ready.size > 1) {
            val (key, oldest) = ready.entries.first()
            ready.remove(key)
            memory -= oldest.bytes
            Images.invalidate(oldest.src)
        }
        return next.src
    }

    private fun scan() {
        phase = Phase.SCANNING
        Thread.ofVirtual().name("Tapestry emotes").start {
            val names = try {
                Files.createDirectories(dir)
                val files = Files.list(dir).use { it.toList() }.asSequence().filter { path -> KINDS.any { path.toString().endsWith(it) } }
                    .map { it to Files.getLastModifiedTime(it) }.sortedByDescending { it.second }.map { it.first }.toList()
                files.drop(MAX_FILES).forEach(Files::deleteIfExists)
                files.take(MAX_FILES).map { it.fileName.toString().substringBeforeLast('.') }
            } catch (error: Exception) {
                logger.warn("Cannot read the emote folder", error)
                emptyList()
            }
            Minecraft.getInstance().execute {
                Images.addFolder(FOLDER, dir)
                stored += names
                phase = Phase.OPEN
                TwitchFrame.dirty = true
            }
        }
    }

    private fun load(id: String) {
        val link = when {
            id.startsWith(SevenTvEmote.PREFIX) -> SevenTvEmote.link(id)
            id.startsWith(TwitchGuests.PREFIX) -> TwitchGuests.link(id)
            else -> HOST + id + VARIANT
        }
        Thread.ofVirtual().name("Tapestry emote").start {
            var retryAt = Long.MAX_VALUE
            val done = try {
                val answer = Web.bytes(link).join()
                val bytes = answer.body()
                if (answer.statusCode() >= 500) retryAt = GameClock.now() + RETRY_MS
                (answer.statusCode() == 200 && bytes.size in 1..MAX_FILE_BYTES).also { if (it) TapestryFiles.replace(dir.resolve(file(id))) { temp -> Files.write(temp, bytes) } }
            } catch (error: Exception) {
                logger.debug("Cannot load the emote $id", error)
                retryAt = GameClock.now() + RETRY_MS
                false
            }
            Minecraft.getInstance().execute {
                loading -= id
                if (done) stored += id else failed[id] = retryAt
                TwitchFrame.dirty = true
            }
        }
    }
}
