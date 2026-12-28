package net.sbo.tapestry.skyblock.pet.data

/**
 * What all pets of one name share.
 *
 * @property skill The skill the pet belongs to, `All`, or null when no skill gives it XP.
 * @param growth The Pet Growth of the pet at level 1 and at level 100, or null without any.
 * @param totals For every rarity the XP a level starts at, with level 1 first.
 */
internal class PetKind(
    val name: String,
    val skill: String?,
    private val growth: Pair<Double, Double>?,
    private val icon: String?,
    private val icons: Map<Int, String>,
    private val totals: List<LongArray>
) {
    val maxLevel get() = totals[0].size

    /** Pets that hatch at level 100 are called an egg before that. */
    val hatches get() = maxLevel > HATCHED

    fun icon(tier: PetTier) = icons[tier.ordinal] ?: icon

    fun start(tier: PetTier, level: Int): Long = totals[tier.ordinal][level.coerceIn(1, maxLevel) - 1]

    fun growth(level: Int): Double {
        val (first, last) = growth ?: return 0.0
        return first + (last - first) * (level.coerceIn(1, HATCHED) - 1) / (HATCHED - 1)
    }

    /** The XP between the two highest levels. */
    fun lastStep(tier: PetTier) = start(tier, maxLevel) - start(tier, maxLevel - 1)

    fun level(tier: PetTier, xp: Double): Int {
        val found = totals[tier.ordinal].binarySearch(xp.toLong())
        return if (found >= 0) found + 1 else -found - 1
    }

    companion object {
        const val HATCHED = 100
    }
}
