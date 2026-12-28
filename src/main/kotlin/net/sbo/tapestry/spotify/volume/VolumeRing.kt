package net.sbo.tapestry.spotify.volume

import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** The pictures of the volume ring. It is open at the bottom like the scale of a real knob, so it spans three quarters of a circle. */
internal object VolumeRing {
    private const val START = -135.0
    private const val PER_PERCENT = 2.7
    private const val RADIUS = 10.4
    private val rings = arrayOfNulls<String>(101)

    /** An SVG source with the ring up to a [level] from 1 to 100. It takes the CSS color. */
    fun src(level: Int): String = rings[level] ?: svg(level).also { rings[level] = it }

    private fun svg(level: Int): String {
        val end = START + level * PER_PERCENT
        val large = if (level * PER_PERCENT > 180) 1 else 0
        val path = "M${point(START)}A$RADIUS $RADIUS 0 $large 1 ${point(end)}"
        return """data:image/svg+xml,<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24">""" +
            """<path fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" d="$path"/></svg>"""
    }

    private fun point(degrees: Double): String {
        val angle = Math.toRadians(degrees)
        return "%.2f %.2f".format(Locale.ROOT, 12 + RADIUS * sin(angle), 12 - RADIUS * cos(angle))
    }
}
