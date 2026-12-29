package net.sbo.tapestry.skyblock.pet.view

import net.sbo.tapestry.style.ArcRing

/** The pictures of the XP ring, a circle that fills up from the top. */
internal class PetRing(private val thickness: Float) : ArcRing(SIZE.toInt(), CENTER - thickness / 2, 0.0, 3.6) {
    override fun shape(level: Int): String {
        val shape = if (level == 100) """circle cx="$CENTER" cy="$CENTER" r="$radius"""" else """path stroke-linecap="round" d="${arc(level)}""""
        return """$shape fill="none" stroke="currentColor" stroke-width="$thickness""""
    }

    companion object {
        const val SIZE = 48f
        private const val CENTER = SIZE / 2
    }
}
