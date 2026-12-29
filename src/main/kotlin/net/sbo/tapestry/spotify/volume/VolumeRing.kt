package net.sbo.tapestry.spotify.volume

import net.sbo.tapestry.style.ArcRing

/** The pictures of the volume ring. It is open at the bottom like the scale of a real knob, so it spans three quarters of a circle. */
internal object VolumeRing : ArcRing(24, 10.4f, -135.0, 2.7) {
    override fun shape(level: Int) = """path fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" d="${arc(level)}""""
}
