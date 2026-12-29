package net.sbo.tapestry.skyblock.scoreboard.source

/** Every power stone unlocks a power with another name, and Hypixel shows the one of the power. */
internal object PowerStones {
    private val powers = mapOf(
        "ACACIA_BIRDHOUSE" to "Forceful", "BEATING_HEART" to "Bloody", "BUBBA_BLISTER" to "Bubba", "CHOCOLATE_CHIP" to "Crumbly", "DARK_ORB" to "Shaded",
        "DISPLACED_LEECH" to "Sanguisuge", "ECCENTRIC_PAINTING" to "Bizarre", "ENDER_MONOCLE" to "Sighted", "ENDER_MONACLE" to "Sighted",
        "END_STONE_SHULKER" to "Adept", "FURBALL" to "Itchy", "GLACITE_SHARD" to "Frozen", "HAZMAT_ENDERMAN" to "Slender", "HORNS_OF_TORMENT" to "Demonic",
        "LUXURIOUS_SPOOL" to "Silky", "MAGMA_URCHIN" to "Hurtful", "MANDRAA" to "Strong", "OBSIDIAN_TABLET" to "Mythical", "PRECIOUS_PEARL" to "Pleasant",
        "ROCK_CANDY" to "Sweet", "SCORCHED_BOOKS" to "Scorching", "SUNFLOWER_BUTTER" to "Buttery", "VITAMIN_DEATH" to "Healthy", "VITAMIN_LIFE" to "Unhealthy"
    )

    /** Takes a stone as `MAGMA_URCHIN` or `Magma Urchin`. The name of a power stays. */
    fun power(name: String) = powers[name.uppercase().replace(' ', '_')] ?: name
}
