package net.sbo.tapestry.library

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import net.minecraft.client.Minecraft
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger

internal object LibraryFiles {
    private const val MAX_NAME = 96

    fun safe(name: String) = name.isNotEmpty() && name.length <= MAX_NAME && !name.startsWith('.') &&
        name.all { it.isLetterOrDigit() || it == ' ' || it == '.' || it == '-' || it == '_' }

    fun extension(name: String) = name.substringAfterLast('.', "").lowercase()

    fun create(folder: Path) {
        try {
            Files.createDirectories(folder)
        } catch (error: IOException) {
            logger.error("Cannot create $folder", error)
        }
    }

    /** The usable files of a folder, sorted by name. None while the folder does not exist. */
    fun list(folder: Path, supported: (name: String) -> Boolean): List<Path> = try {
        if (!Files.isDirectory(folder)) emptyList() else Files.list(folder).use { stream ->
            stream.toList().filter { file -> file.fileName.toString().let { supported(it) && safe(it) } && Files.isRegularFile(file) }
                .sortedBy { it.fileName.toString().lowercase() }
        }
    } catch (error: IOException) {
        logger.warn("Cannot list $folder", error)
        emptyList()
    }

    /** The line that names the files an [import] refused, or null when it took all. */
    fun notice(refused: List<String>) = if (refused.isEmpty()) null else "Not imported: " + refused.joinToString(", ")

    /** The reason to refuse a file above [max] bytes, for [import]. */
    fun tooLarge(file: Path, max: Long): String? = if (Files.size(file) > max) "larger than ${max / 1024 / 1024} MB" else null

    /**
     * Copies files into a folder off the client thread. A file that is already in it is used as it is.
     * @param refuse Gives the reason when a file cannot be used, else null.
     * @param done Runs on the client thread with the stored names and the refused files, but not for an empty list.
     */
    fun import(folder: Path, paths: List<Path>, refuse: (name: String, file: Path) -> String?, done: (added: List<String>, refused: List<String>) -> Unit) {
        if (paths.isEmpty()) return
        Thread.ofVirtual().name("Tapestry import").start {
            val added = ArrayList<String>()
            val refused = ArrayList<String>()
            for (path in paths) {
                val name = path.fileName?.toString() ?: continue
                try {
                    val reason = refuse(name, path)
                    val inside = path.toAbsolutePath().normalize().parent == folder.toAbsolutePath().normalize()
                    if (reason != null) refused += "$name ($reason)" else added += if (inside && safe(name)) name else copyInto(folder, path, name)
                } catch (error: IOException) {
                    logger.warn("Cannot import $path", error)
                    refused += name
                }
            }
            Minecraft.getInstance().execute { done(added, refused) }
        }
    }

    /**
     * Copies a file into a folder of Tapestry and returns the stored name. Keep it off the client thread.
     * An equal file with the same name is reused. Another file with the same name gets a number.
     */
    fun copyInto(folder: Path, from: Path, original: String): String {
        val name = clean(original)
        var candidate = name
        var n = 2
        while (true) {
            val target = folder.resolve(candidate)
            if (Files.notExists(target)) break
            if (Files.size(target) == Files.size(from) && Files.mismatch(target, from) == -1L) return candidate
            val end = "-" + n++ + "." + name.substringAfterLast('.')
            candidate = name.substringBeforeLast('.').take(MAX_NAME - end.length) + end
        }
        TapestryFiles.copy(from, folder.resolve(candidate))
        return candidate
    }

    private fun clean(name: String): String {
        val dot = name.lastIndexOf('.')
        val ext = if (dot in 1 until name.lastIndex) name.substring(dot + 1).lowercase().take(16) else "png"
        val raw = if (dot > 0) name.substring(0, dot) else name
        val limit = (MAX_NAME - ext.length - 1).coerceAtLeast(1)
        val base = raw.map { if (it.isLetterOrDigit() || it == '-' || it == '_' || it == ' ') it else '_' }
            .joinToString("").trim().trimStart('.').take(limit).ifEmpty { "texture" }
        return "$base.$ext"
    }
}
