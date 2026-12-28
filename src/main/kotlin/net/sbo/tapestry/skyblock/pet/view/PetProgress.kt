package net.sbo.tapestry.skyblock.pet.view

import net.sbo.tapestry.skyblock.pet.data.Pet

/**
 * How far a pet is in its level. With [endless] the levels go on after the highest one, each as long as the last real level.
 * [needed] is 0 when there is no next level.
 */
internal class PetProgress(pet: Pet, endless: Boolean) {
    val level: Int
    val xp: Double
    val needed: Long
    val percent get() = if (needed == 0L) FULL else (xp * FULL / needed).coerceIn(0.0, FULL)

    init {
        val last = pet.kind.lastStep(pet.shownTier)
        val more = if (endless && pet.maxed) (pet.progress / last).toInt() else 0
        level = pet.level + more
        xp = pet.progress - more * last
        needed = if (endless && pet.maxed) last else pet.needed
    }

    private companion object {
        const val FULL = 100.0
    }
}
