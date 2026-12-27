package net.sbo.tapestry.spotify

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.CRC32
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.spotify.debug.SpotifyDebug

/**
 * The covers of the last songs as files in `.cache/tapestry/covers`, because WeaveUI loads pictures from there. It belongs to the thread
 * of [SpotifyLink].
 */
internal class SpotifyCovers {
    private var track: Track? = null
    private var name: String? = null
    private var looks = 0
    private val kept = ArrayDeque<String>()

    init {
        Files.createDirectories(dir)
        Files.list(dir).use { files -> files.toList() }.forEach(::remove)
    }

    /** Spotify can still have the old picture, or none, right after a song change. So it looks a few more times. */
    fun of(next: Track, load: () -> ByteArray?): String? {
        if (!next.same(track)) {
            track = next
            looks = 0
        }
        if (looks < LOOKS) {
            looks++
            name = picture(load) ?: name.takeIf { looks > 1 }
        }
        return name
    }

    /** A picture that cannot be read is no reason to lose the song. */
    private fun picture(load: () -> ByteArray?): String? = try {
        load().also { bytes -> SpotifyDebug.state("Cover") { bytes?.let { "${it.size} bytes" } ?: "none" } }?.let(::store)
    } catch (error: Exception) {
        logger.debug("Cannot read the cover", error)
        SpotifyDebug.state("Cover") { "failed, " + SpotifyDebug.describe(error) }
        null
    }

    private fun store(bytes: ByteArray): String {
        val png = bytes.size > 1 && bytes[1] == 'P'.code.toByte()
        val next = "%08x".format(CRC32().apply { update(bytes) }.value) + if (png) ".png" else ".jpg"
        if (next in kept) return next
        Files.write(dir.resolve(next), bytes)
        kept += next
        while (kept.size > KEEP) remove(dir.resolve(kept.removeFirst()))
        return next
    }

    private fun remove(file: Path) {
        try {
            Files.deleteIfExists(file)
        } catch (_: IOException) {
            return
        }
    }

    companion object {
        private const val LOOKS = 6
        private const val KEEP = 20
        val dir: Path by lazy { TapestryFiles.cache("covers") }
    }
}
