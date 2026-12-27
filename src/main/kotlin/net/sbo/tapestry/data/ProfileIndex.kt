package net.sbo.tapestry.data

/**
 * The names of all profiles, the inactive ones and the islands that switch between them.
 * @property current The active profile. Its content is in [AccountLayout].
 * @property fallback The profile the user picked last. It is active on every island without an own one.
 * @property others Every inactive profile by name.
 * @property islands The bound profile by the mode of the island, like `hub`.
 */
internal data class ProfileIndex(
    val current: String = "Default",
    val fallback: String = "Default",
    val others: Map<String, SavedProfile> = emptyMap(),
    val islands: Map<String, String> = emptyMap()
) {
    val names get() = (others.keys + current).sortedBy { it.lowercase() }

    fun freeName() = generateSequence(others.size + 2) { it + 1 }.map { "Profile $it" }.first { it != current && it !in others }

    /** Whether a new profile can have this name. */
    fun free(name: String) = valid(name) && name != current && name !in others

    fun rename(name: String, to: String): ProfileIndex {
        require(free(to))
        fun next(value: String) = if (value == name) to else value
        return ProfileIndex(next(current), next(fallback), others.mapKeys { next(it.key) }, islands.mapValues { next(it.value) })
    }

    /** Removes an inactive profile. Islands bound to it use the fallback again. When it was the fallback the active profile takes that place. */
    fun remove(name: String): ProfileIndex {
        require(name in others)
        return copy(fallback = if (fallback == name) current else fallback, others = others - name, islands = islands.filterValues { it != name })
    }

    companion object {
        fun valid(name: String) = name.length in 1..32 && name == name.trim() && name.none { it.isISOControl() }
    }
}
