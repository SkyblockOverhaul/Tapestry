package net.sbo.tapestry.skyblock.pet.data

/**
 * One pet of the player as it is saved.
 *
 * @property tier Without the Tier Boost.
 * @property mark The color code of the star behind the name of a pet with a skin.
 * @property icon The head from a menu, which also shows the skin.
 * @property uuid Null until a menu showed the pet, because the player list and the chat never tell it.
 */
internal data class Pet(
    val id: String,
    val tier: PetTier,
    val xp: Double = 0.0,
    val item: String? = null,
    val mark: String? = null,
    val icon: String? = null,
    val uuid: String? = null
) {
    val kind get() = PetCatalog.kind(id)
    val shownTier get() = if (item == PetCatalog.TIER_BOOST) tier.above else tier
    val level get() = kind.level(shownTier, xp)
    val name get() = PetCatalog.nameOf(kind, level)
    val maxed get() = level >= kind.maxLevel

    /** The XP since the current level started. For a pet at its highest level it is the overflow XP. */
    val progress get() = (xp - kind.start(shownTier, level)).coerceAtLeast(0.0)

    /** The XP from this level to the next one, or 0 at the highest level. */
    val needed get() = if (maxed) 0L else kind.start(shownTier, level + 1) - kind.start(shownTier, level)

    companion object {
        /** For a rarity read from a name color, which already has the Tier Boost in it. */
        fun seen(id: String, shown: PetTier, xp: Double, item: String?, mark: String?) =
            Pet(id, if (item == PetCatalog.TIER_BOOST) shown.below else shown, xp, item, mark)
    }
}
