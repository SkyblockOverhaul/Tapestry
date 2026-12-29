package net.sbo.tapestry.data

import com.google.gson.Gson
import com.google.gson.JsonObject
import java.nio.file.Path
import net.sbo.tapestry.io.TapestryFiles

/**
 * The file of one account with one value per SkyBlock profile. Hypixel names the profile only a moment after a join, so until then the last
 * one counts.
 *
 * @param extra Reads what stands beside the profiles.
 * @param check Throws for a value that misses a field, because then the file is kept as broken.
 */
internal class ProfileFile<T : Any>(
    private val file: Path, private val type: Class<T>, private val create: () -> T, private val extra: (JsonObject) -> Unit = {}, private val check: (T) -> Unit
) {
    private val gson = Gson()
    private val values = LinkedHashMap<String, T>()
    var profile = ""
        private set
    val value get() = values.getOrPut(profile, create)

    init {
        TapestryFiles.read(file, ::read) ?: values.clear()
    }

    private fun read(root: JsonObject) {
        for ((name, value) in root.getAsJsonObject(PROFILES).entrySet()) values[name] = requireNotNull(gson.fromJson(value, type)).also(check)
        profile = root.get(PROFILE).asString
        extra(root)
    }

    /** True when another profile is active now. What was seen before the first name belongs to that profile. */
    fun use(name: String): Boolean {
        if (name.isEmpty() || name == profile) return false
        if (profile.isEmpty()) values.remove(profile)?.let { values.putIfAbsent(name, it) }
        profile = name
        return true
    }

    /** @param add Writes what stands beside the profiles. */
    fun save(add: (JsonObject) -> Unit = {}) {
        val profiles = JsonObject()
        for ((name, value) in values) profiles.add(name, gson.toJsonTree(value))
        val root = JsonObject()
        root.addProperty(PROFILE, profile)
        root.add(PROFILES, profiles)
        add(root)
        LayoutStore.write(file, root)
    }

    private companion object {
        const val PROFILE = "profile"
        const val PROFILES = "profiles"
    }
}
