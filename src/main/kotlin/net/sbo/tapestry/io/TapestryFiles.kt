package net.sbo.tapestry.io

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import net.fabricmc.loader.api.FabricLoader

/** The folders of Tapestry and how files get into them. */
internal object TapestryFiles {
    fun config(name: String): Path = FabricLoader.getInstance().configDir.resolve("tapestry/$name")

    fun cache(name: String): Path = FabricLoader.getInstance().gameDir.resolve(".cache/tapestry/$name")

    /**
     * Puts a file in place through a hidden temp file beside it, so [target] is never half written. A failure throws and leaves the old file.
     * @param fill Writes the content into the temp file it gets.
     */
    fun replace(target: Path, fill: (temp: Path) -> Unit) {
        Files.createDirectories(target.parent)
        val temp = Files.createTempFile(target.parent, ".tapestry-", ".tmp")
        try {
            fill(temp)
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    fun copy(from: Path, target: Path) = replace(target) { Files.copy(from, it, StandardCopyOption.REPLACE_EXISTING) }

    /** Reads a small JSON file with [parse]. Null when there is none or when it is broken. A broken one is kept, see [keepBroken]. */
    fun <T> read(file: Path, parse: (JsonObject) -> T): T? {
        if (!Files.isRegularFile(file)) return null
        return try {
            parse(JsonParser.parseString(Files.readString(file)).asJsonObject)
        } catch (error: Exception) {
            logger.warn("Cannot read {}", file, error)
            keepBroken(file)
            null
        }
    }

    /** Moves a file that cannot be read to `<name>.broken`, so the next save does not write over it. */
    fun keepBroken(file: Path) {
        try {
            Files.move(file, file.resolveSibling(file.fileName.toString() + ".broken"), StandardCopyOption.REPLACE_EXISTING)
        } catch (error: IOException) {
            logger.warn("Cannot keep the unreadable file {}", file, error)
        }
    }
}
