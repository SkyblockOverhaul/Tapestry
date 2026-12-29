package net.sbo.tapestry.skyblock.scoreboard.transfer

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.nio.file.Files
import java.util.Locale
import net.fabricmc.loader.api.FabricLoader
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.skyblock.scoreboard.source.BoardMemory
import net.sbo.tapestry.skyblock.scoreboard.source.PowerStones

/**
 * Hypixel shows some values only in menus. The library behind Custom Scoreboard saved those it saw, so after an import nobody has to open the
 * menus again. Values Tapestry already knows stay.
 */
internal object StoredValues {
    private const val DATA = "@skyblockapi:data"
    private val icons = mapOf(
        "HEALTH" to '\uE010', "DEFENSE" to '\uE008', "SPEED" to '\uE022', "STRENGTH" to '\uE00D', "INTELLIGENCE" to '\uE003', "CRIT_DAMAGE" to '\uE007',
        "CRIT_CHANCE" to '\uE02C', "ATTACK_SPEED" to '\uE001'
    )

    /** @param account The id of the player without dashes. */
    fun fill(memory: BoardMemory, account: String, profile: String) {
        attempt { read("maxwell", account, profile)?.let { accessories(memory, it) } }
        attempt { if (memory.kernels == null) memory.kernels = read("currency", account, profile)?.get("kernels")?.asLong?.takeIf { it > 0 } }
    }

    /** Another version of the library can save a value in another way. The other values still come along then. */
    private fun attempt(action: () -> Unit) {
        try {
            action()
        } catch (error: Exception) {
            logger.warn("Cannot take over a saved value", error)
        }
    }

    private fun read(name: String, account: String, profile: String): JsonObject? {
        val file = FabricLoader.getInstance().configDir.resolve("skyblockapi/$name.json")
        return if (Files.isRegularFile(file)) find(Files.readString(file), account, profile) else null
    }

    fun find(text: String, account: String, profile: String): JsonObject? {
        val players = JsonParser.parseString(text).asJsonObject.getAsJsonObject(DATA) ?: return null
        return players.entrySet().firstOrNull { it.key.replace("-", "") == account }?.value?.asJsonObject?.getAsJsonObject(profile)
    }

    fun accessories(memory: BoardMemory, saved: JsonObject) {
        if (memory.power == null) memory.power = saved.get("power")?.asString?.takeIf { it != "NO_POWER" }?.split('_')?.joinToString(" ") { word ->
            word.lowercase().replaceFirstChar(Char::uppercase)
        }?.let(PowerStones::power)
        if (memory.accessoryPower == null) memory.accessoryPower = saved.get("accessory_power")?.asInt?.takeIf { it > 0 }?.let { "%,d".format(Locale.US, it) }
        if (memory.tunings.isEmpty()) memory.tunings = pairs(saved.get("tunings")).mapNotNull { (stat, value) ->
            icons[stat.uppercase()]?.let { value.removeSuffix(".0") + it }
        }
    }

    /** Either a list of objects with a stat and a value or one object with the stats as keys. */
    private fun pairs(saved: JsonElement?): List<Pair<String, String>> = when (saved) {
        is JsonObject -> saved.entrySet().map { it.key to it.value.asString }
        is JsonArray -> saved.mapNotNull { entry ->
            val parts = (entry as? JsonObject)?.entrySet()?.mapNotNull { it.value as? JsonPrimitive }.orEmpty()
            val stat = parts.firstOrNull { it.isString } ?: return@mapNotNull null
            stat.asString to (parts.firstOrNull { it.isNumber } ?: return@mapNotNull null).asString
        }
        else -> emptyList()
    }
}
