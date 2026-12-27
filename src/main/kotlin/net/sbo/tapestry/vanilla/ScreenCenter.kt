package net.sbo.tapestry.vanilla

import kotlin.math.roundToInt
import net.minecraft.client.Minecraft

/**
 * The exact middle of the window in GUI px. The camera looks through this point, so world lines and aim end there.
 * Half the scaled size is not the same: Minecraft rounds that size up when the window does not divide by the GUI scale.
 */
internal object ScreenCenter {
    private val window get() = Minecraft.getInstance().window
    private val unit get() = window.guiScale.toFloat().coerceAtLeast(1f)
    val x get() = window.width / (2f * unit)
    val y get() = window.height / (2f * unit)

    fun snap(value: Float) = (value * unit).roundToInt() / unit
}
