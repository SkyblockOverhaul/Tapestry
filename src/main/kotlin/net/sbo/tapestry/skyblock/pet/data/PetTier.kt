package net.sbo.tapestry.skyblock.pet.data

/** The rarities in the order Hypixel numbers them. Saved pets hold the names, so never rename one. */
internal enum class PetTier(val code: Char, val color: String) {
    COMMON('f', "#e4e6eaff"),
    UNCOMMON('a', "#74dc7eff"),
    RARE('9', "#6f8fffff"),
    EPIC('5', "#bd70f5ff"),
    LEGENDARY('6', "#ffb84dff"),
    MYTHIC('d', "#ff85dcff"),
    SPECIAL('c', "#ff6e6eff"),
    VERY_SPECIAL('c', "#ff6e6eff");

    val above get() = entries.getOrNull(ordinal + 1) ?: this
    val below get() = entries.getOrNull(ordinal - 1) ?: this

    companion object {
        fun of(code: Char) = entries.firstOrNull { it.code == code }
    }
}
