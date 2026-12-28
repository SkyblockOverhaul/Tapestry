package net.sbo.tapestry.skyblock.pet

import kotlin.math.abs

/** Everything Tapestry remembers about the pets of one SkyBlock profile. It is saved as JSON. */
internal class PetBox {
    /** All pets by their uuid. */
    val pets = LinkedHashMap<String, Pet>()

    /** The uuid of the active pet. */
    var current: String? = null

    /** The pets in the three Exp Share slots, empty for a free one. */
    var shared: List<String> = emptyList()
    var taming = 0
    var crest = 1.0
    val shards = HashMap<String, Shard>()

    fun shard(name: String) = shards[name]?.takeIf { it.on }?.level ?: 0

    /** The only pet that fits everything that is known, or null. With [itemKnown] a missing [item] means that it holds none. */
    fun find(read: PetRead, item: String? = null, itemKnown: Boolean = item != null, markKnown: Boolean = read.mark != null, xp: Double? = null) =
        pets.values.singleOrNull { pet ->
            fits(pet, read, item, itemKnown, markKnown) && (read.level == null || pet.level == read.level) &&
                (xp == null || abs(pet.xp - xp) <= (xp * XP_ERROR).coerceAtLeast(1.0))
        }

    /**
     * For a pet that got XP while nobody watched, so it is further than its saved state. A second pet that could be it gives null, also one
     * at exactly the level that was read.
     */
    fun behind(read: PetRead, item: String?, itemKnown: Boolean, markKnown: Boolean): Pet? {
        val level = read.level ?: return null
        return pets.values.singleOrNull { fits(it, read, item, itemKnown, markKnown) && it.level <= level }
    }

    private fun fits(pet: Pet, read: PetRead, item: String?, itemKnown: Boolean, markKnown: Boolean) =
        PetCatalog.matches(pet.kind, read.name) && (read.tier == null || pet.shownTier.code == read.tier.code) &&
            (!itemKnown || pet.item == item) && (!markKnown || pet.mark == read.mark)

    private companion object {
        const val XP_ERROR = 0.01
    }
}
