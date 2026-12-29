package net.sbo.tapestry.editor.move

import kotlin.math.abs
import net.sbo.tapestry.api.editor.EditorTarget

/**
 * Selects several elements with a rectangle the user draws. They move together until something else is selected, without becoming a group.
 */
internal class AreaSelect {
    val targets = ArrayList<EditorTarget>()
    private var pressed = false
    private var startX = 0f
    private var startY = 0f
    private var endX = 0f
    private var endY = 0f

    /** True once the mouse left the spot of the press. A plain click never selects an area. */
    var drawing = false
        private set

    val left get() = minOf(startX, endX)
    val right get() = maxOf(startX, endX)
    val top get() = minOf(startY, endY)
    val bottom get() = maxOf(startY, endY)

    fun press(x: Double, y: Double) {
        clear()
        pressed = true
        startX = x.toFloat()
        startY = y.toFloat()
        endX = startX
        endY = startY
    }

    /** Takes every element the area touches. One that surrounds the start stays out, like a frame around the wanted elements. False without a press. */
    fun drag(x: Double, y: Double, all: List<EditorTarget>, usable: (EditorTarget) -> Boolean): Boolean {
        if (!pressed) return false
        endX = x.toFloat()
        endY = y.toFloat()
        if (abs(endX - startX) >= SLOP || abs(endY - startY) >= SLOP) drawing = true
        if (!drawing) return true
        targets.clear()
        for (target in all) if (touches(target) && usable(target)) targets += target
        return true
    }

    private fun touches(target: EditorTarget): Boolean {
        val x = target.renderX
        val y = target.renderY
        val endX = x + target.drawnWidth
        val endY = y + target.drawnHeight
        if (startX >= x && startX < endX && startY >= y && startY < endY) return false
        return x < right && endX > left && y < bottom && endY > top
    }

    /** Ends the rectangle and keeps what it selected. True when one was drawn. */
    fun release(): Boolean {
        val drawn = drawing
        pressed = false
        drawing = false
        return drawn
    }

    fun clear() {
        release()
        targets.clear()
    }

    private companion object {
        const val SLOP = 3f
    }
}
