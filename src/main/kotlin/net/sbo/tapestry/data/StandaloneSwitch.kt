package net.sbo.tapestry.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger

/** The master switch stored in config/tapestry/settings.json. Tapestry starts on by default. */
internal object StandaloneSwitch {
    private val file = TapestryFiles.config("settings.json")

    var enabled = read()
        private set

    /** A missing file counts as on. A broken one keeps Tapestry off. */
    private fun read(): Boolean = try {
        if (!Files.exists(file)) true
        else JsonParser.parseString(Files.readString(file)).asJsonObject.get("enabled")?.asBoolean != false
    } catch (error: Exception) {
        logger.error("Cannot read Tapestry settings. Tapestry stays off.", error)
        false
    }

    fun set(value: Boolean) {
        if (value == enabled) return
        enabled = value
        LayoutStore.write(file, JsonObject().apply { addProperty("enabled", value) })
    }
}
