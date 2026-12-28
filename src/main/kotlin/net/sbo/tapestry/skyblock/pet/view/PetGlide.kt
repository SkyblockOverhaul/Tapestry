package net.sbo.tapestry.skyblock.pet.view

import net.sbo.tapestry.skyblock.pet.data.Pet

/** Lets the shown XP run to a new value in place of a jump. */
internal class PetGlide {
    private var pet: Any? = null
    private var from = 0.0
    private var to = 0.0
    private var start = 0L

    fun moves(now: Long) = from != to && now - start < TIME_MS

    /** The XP to show now. Another pet, less XP and more than a whole level at once jump. */
    fun xp(next: Pet, now: Long, on: Boolean): Double {
        val key = next.uuid ?: next.id
        if (!on || key != pet || next.xp < to || next.xp - to > next.kind.lastStep(next.shownTier)) {
            from = next.xp
            to = next.xp
        } else if (next.xp > to) {
            from = value(now)
            to = next.xp
            start = now
        }
        pet = key
        return value(now)
    }

    private fun value(now: Long): Double {
        val left = 1.0 - ((now - start) / TIME_MS.toDouble()).coerceIn(0.0, 1.0)
        return to - (to - from) * left * left * left
    }

    private companion object {
        const val TIME_MS = 750L
    }
}
