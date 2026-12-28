package net.sbo.tapestry.skyblock.pet.view

import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** The pictures of the XP ring, a circle that fills up from the top. They take the CSS color. */
internal class PetRing(private val thickness: Float) {
    private val radius = CENTER - thickness / 2
    private val rings = arrayOfNulls<String>(101)

    /** An SVG source with the ring up to a [level] from 1 to 100. */
    fun src(level: Int): String = rings[level] ?: svg(level).also { rings[level] = it }

    private fun svg(level: Int): String {
        val shape = if (level == 100) """circle cx="$CENTER" cy="$CENTER" r="$radius""""
        else """path stroke-linecap="round" d="M${point(0)}A$radius $radius 0 ${if (level > 50) 1 else 0} 1 ${point(level)}""""
        return """data:image/svg+xml,<svg xmlns="http://www.w3.org/2000/svg" width="48" height="48" viewBox="0 0 48 48">""" +
            """<$shape fill="none" stroke="currentColor" stroke-width="$thickness"/></svg>"""
    }

    private fun point(level: Int): String {
        val angle = Math.toRadians(level * 3.6)
        return "%.2f %.2f".format(Locale.ROOT, CENTER + radius * sin(angle), CENTER - radius * cos(angle))
    }

    companion object {
        const val SIZE = 48f
        private const val CENTER = SIZE / 2
    }
}
