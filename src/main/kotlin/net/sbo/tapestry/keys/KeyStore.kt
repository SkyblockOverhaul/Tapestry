package net.sbo.tapestry.keys

import com.google.gson.JsonObject
import java.nio.file.Files
import net.fabricmc.loader.api.FabricLoader
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger

/** Global shortcuts live outside shared layouts. Keep the old peek value for accounts that have not loaded yet. */
internal object KeyStore {
    private const val PREFIX = "key_key.tapestry."
    private val file get() = TapestryFiles.config("keybinds.json")

    fun read(): JsonObject {
        TapestryFiles.read(file) { it }?.let { return it }
        val options = FabricLoader.getInstance().gameDir.resolve("options.txt")
        return try {
            if (Files.notExists(options)) JsonObject()
            else Files.newBufferedReader(options).use { legacy(it.lineSequence()) }.also { if (it.size() > 0) save(it) }
        } catch (error: Exception) {
            logger.warn("Cannot import old Tapestry shortcuts", error)
            JsonObject()
        }
    }

    fun legacy(lines: Sequence<String>) = JsonObject().apply {
        for (line in lines) {
            if (!line.startsWith(PREFIX) || ':' !in line) continue
            val name = line.substringAfter(':')
            if (name.isNotBlank() && name != "key.keyboard.unknown") addProperty(line.substringBefore(':').removePrefix(PREFIX), name)
        }
    }

    fun save(values: JsonObject) = LayoutStore.write(file, values.deepCopy())
}
