package net.sbo.tapestry.skyblock.pet.data

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import java.nio.file.Path
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.io.TapestryFiles
import net.sbo.tapestry.io.logger

/**
 * The pets of one account in `config/tapestry/pets/<account>.json`, one [PetBox] per SkyBlock profile. Hypixel names the profile only a
 * moment after a join, so until then the last one counts.
 */
internal class PetStore(private val file: Path) {
    private val gson = Gson()
    private val boxes = LinkedHashMap<String, PetBox>()
    var profile = ""
        private set
    val box get() = boxes.getOrPut(profile) { PetBox() }

    init {
        try {
            if (Files.exists(file)) read()
        } catch (error: Exception) {
            logger.warn("Cannot read the saved pets, the file is kept as {}.broken", file.fileName, error)
            boxes.clear()
            TapestryFiles.keepBroken(file)
        }
    }

    private fun read() {
        val root = JsonParser.parseString(Files.readString(file)).asJsonObject
        for ((name, value) in root.getAsJsonObject(PROFILES).entrySet()) boxes[name] = filled(gson.fromJson(value, PetBox::class.java))
        profile = root.get(PROFILE).asString
    }

    /** A file edited by hand can miss fields that are never null in the code. */
    @Suppress("SENSELESS_COMPARISON")
    private fun filled(box: PetBox): PetBox {
        requireNotNull(box.shared)
        requireNotNull(box.shards)
        box.loose.values.removeIf { it.id == null || it.tier == null }
        box.pets.values.removeIf { it.id == null || it.tier == null }
        return box
    }

    /** True when another profile is active now. What was seen before the first name belongs to that profile. */
    fun use(name: String): Boolean {
        if (name.isEmpty() || name == profile) return false
        if (profile.isEmpty()) boxes.remove(profile)?.let { boxes.putIfAbsent(name, it) }
        profile = name
        return true
    }

    fun save() {
        val profiles = JsonObject()
        for ((name, box) in boxes) profiles.add(name, gson.toJsonTree(box))
        val root = JsonObject()
        root.addProperty(PROFILE, profile)
        root.add(PROFILES, profiles)
        LayoutStore.write(file, root)
    }

    companion object {
        private const val PROFILE = "profile"
        private const val PROFILES = "profiles"

        fun of(account: String) = PetStore(TapestryFiles.config("pets/$account.json"))
    }
}
