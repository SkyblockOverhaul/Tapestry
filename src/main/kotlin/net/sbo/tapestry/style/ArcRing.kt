package net.sbo.tapestry.style

import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * The pictures of a ring that fills up clockwise, one per level from 1 to 100. They take the CSS color.
 * @param size Width and height of the picture.
 * @param start Where level 0 is, in degrees from the top.
 * @param perLevel The degrees of one level.
 */
internal abstract class ArcRing(private val size: Int, protected val radius: Float, private val start: Double, private val perLevel: Double) {
    private val rings = arrayOfNulls<String>(101)

    /** An SVG source with the ring up to [level]. */
    fun src(level: Int): String = rings[level]
        ?: """data:image/svg+xml,<svg xmlns="http://www.w3.org/2000/svg" width="$size" height="$size" viewBox="0 0 $size $size"><${shape(level)}/></svg>""".also { rings[level] = it }

    /** The SVG element of a level without its brackets. */
    protected abstract fun shape(level: Int): String

    protected fun arc(level: Int) = "M${point(0)}A$radius $radius 0 ${if (level * perLevel > 180) 1 else 0} 1 ${point(level)}"

    private fun point(level: Int): String {
        val angle = Math.toRadians(start + level * perLevel)
        return "%.2f %.2f".format(Locale.ROOT, size / 2 + radius * sin(angle), size / 2 - radius * cos(angle))
    }
}
