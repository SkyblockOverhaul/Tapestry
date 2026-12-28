package net.sbo.tapestry.spotify.volume

import kotlin.math.abs
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.spotify.view.SpotifyView

/** Turns the mouse on the volume of the element into a new [volume]. A click on the speaker or on the knob mutes. */
internal class VolumeGrip(private val volume: SpotifyVolume, private val view: SpotifyView) {
    private class Held(val x: Double, val y: Double, val level: Int, val bar: Boolean) {
        var moved = bar
    }

    private var held: Held? = null
    private var rest = 0.0

    /** True when the press was on the volume. */
    fun press(element: WeaveUIElement, x: Double, y: Double, now: Long): Boolean {
        val level = volume.level ?: return false
        if (view.over(element, SpeakerParts.BAR, x, y)) {
            held = Held(x, y, level, true)
            volume.set(now, along(element, x))
        } else if (view.over(element, SpeakerParts.KNOB, x, y)) held = Held(x, y, level, false)
        else if (view.over(element, SpeakerParts.ICON, x, y)) volume.mute(now)
        else return false
        return true
    }

    /** Follows the mouse. Runs every tick and once more before [drop]. */
    fun drag(element: WeaveUIElement, mc: Minecraft, now: Long) {
        val start = held ?: return
        val x = mc.mouseHandler.getScaledXPos(mc.window)
        val way = start.y - mc.mouseHandler.getScaledYPos(mc.window) + x - start.x
        if (abs(way) >= SLACK) start.moved = true
        if (start.moved) volume.set(now, if (start.bar) along(element, x) else start.level + way.roundToInt())
    }

    /** The button went up. Without a move it was a click. */
    fun drop(now: Long) {
        if (held?.moved == false) volume.mute(now)
        held = null
    }

    /** A touchpad sends many small amounts, so what is left of a step counts for the next one. */
    fun scroll(amount: Double, step: Int, now: Long) {
        if (amount * rest < 0) rest = 0.0
        rest += amount * step
        val whole = rest.toInt()
        rest -= whole
        if (whole != 0) volume.step(now, whole)
    }

    private fun along(element: WeaveUIElement, x: Double) = (view.along(element, SpeakerParts.BAR, x) * 100f).roundToInt()

    fun release() {
        held = null
    }

    private companion object {
        const val SLACK = 2.0
    }
}
