package net.sbo.tapestry.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files

/**
 * The master switch stored in config/tapestry/settings.json. Tapestry starts on by default.
 * The file is read once on first use. A change writes it on the IO worker.
 */
internal object StandaloneSwitch {
    private val file = FabricLoader.getInstance().configDir.resolve("tapestry/settings.json")
    private val logger = System.getLogger("Tapestry")

    var enabled = read()
        private set

    private fun read(): Boolean = try {
        if (!Files.exists(file)) true
        else JsonParser.parseString(Files.readString(file)).asJsonObject.get("enabled")?.asBoolean != false
    } catch (error: Exception) {
        logger.log(System.Logger.Level.ERROR, "Cannot read Tapestry settings. Tapestry stays off.", error)
        false
    }

    fun set(value: Boolean) {
        if (value == enabled) return
        enabled = value
        LayoutStore.write(file, JsonObject().apply { addProperty("enabled", value) })
    }
}
