package net.sbo.tapestry.skyblock.pet.data

import kotlin.math.abs
import net.sbo.tapestry.skyblock.pet.read.PetRead

/** Everything Tapestry remembers about the pets of one SkyBlock profile. It is saved as JSON. */
internal class PetBox {
    /** All pets by their uuid. */
    val pets = LinkedHashMap<String, Pet>()

    /** Pets the player list showed with their XP while no menu did, so they have no uuid. The key is what a chat message tells about them. */
    val loose = LinkedHashMap<String, Pet>()

    /** The uuid of the active pet. */
    var current: String? = null

    /** The pets in the three Exp Share slots, empty for a free one. */
    var shared: List<String> = emptyList()
    var taming = 0
    var crest = 1.0
    val shards = HashMap<String, Shard>()

    fun shard(name: String) = shards[name]?.takeIf { it.on }?.level ?: 0

    /**
     * The only pet that fits everything that is known, or null. With [itemKnown] a missing [item] means that it holds none.
     * The star is only a hint. Hypixel does not color it the same everywhere, and some menus leave it out. So without a match any star
     * counts, and then the star does not matter.
     */
    fun find(read: PetRead, item: String? = null, itemKnown: Boolean = item != null, markKnown: Boolean = read.mark != null, xp: Double? = null): Pet? {
        fun only(star: (Pet) -> Boolean) = pets.values.singleOrNull { pet ->
            star(pet) && fits(pet, read, item, itemKnown, false) && (read.level == null || pet.level == read.level) &&
                (xp == null || abs(pet.xp - xp) <= (xp * XP_ERROR).coerceAtLeast(1.0))
        }
        if (!markKnown) return only { true }
        return only { it.mark == read.mark } ?: only { read.mark != null && it.mark != null } ?: only { true }
    }

    private fun key(id: String, tier: PetTier, item: String?) = "$id/${tier.code}/${item.orEmpty()}"

    fun isLoose(pet: Pet) = pet.uuid == null && key(pet.id, pet.shownTier, pet.item) in loose

    fun putLoose(pet: Pet) {
        loose[key(pet.id, pet.shownTier, pet.item)] = pet
    }

    /** The saved XP is only right for a pet that did not fall behind the [level] of the message. */
    fun findLoose(read: PetRead, item: String?, itemKnown: Boolean) = loose.values.singleOrNull { pet ->
        fits(pet, read, item, itemKnown, false) && (read.level == null || pet.level in read.level - 1..read.level)
    }

    /** A menu showed all there is to know, so the pet needs no second entry. */
    fun dropLoose(pet: Pet) {
        loose.remove(key(pet.id, pet.shownTier, pet.item))
    }

    /** Whether a known pet of this name has exactly this star. */
    fun starred(read: PetRead) = pets.values.any { it.mark == read.mark && PetCatalog.matches(it.kind, read.name) }

    /** The skin for a pet that fits none of the known ones, when all known ones of its kind look the same. */
    fun icon(read: PetRead): String? =
        pets.values.filter { fits(it, read, null, itemKnown = false, markKnown = false) }.mapTo(HashSet()) { it.icon }.singleOrNull()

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
