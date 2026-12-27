package net.sbo.tapestry.editor.move

import kotlin.math.abs
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.vanilla.VanillaLayer

/**
 * Moves one element together with its group and keeps all of them on the screen. The offsets and limits are collected once per gesture, so
 * moving costs one pass and no snapshots.
 */
internal class GroupMove {
    val targets = ArrayList<EditorTarget>()
    private var start = FloatArray(0)
    private var minX = 0f
    private var maxX = 0f
    private var minY = 0f
    private var maxY = 0f

    /**
     * Prepares a move from the current places. [members] are the ids of the group, or null to move the element alone. False when a member
     * is missing, locked or hidden. Elements of features that are off do not count.
     */
    fun begin(target: EditorTarget, members: List<String>?, items: List<EditorTarget>, width: Int, height: Int): Boolean {
        targets.clear()
        targets.add(target)
        if (members != null) {
            for (id in members) {
                if (id == target.editorId || id == SkyBlockHud.mergedOverflow?.editorId || gone(id)) continue
                val other = items.firstOrNull { it.editorId == id } ?: return false
                if (other.locked || other.hidden) return false
                targets.add(other)
            }
        }
        if (start.size < targets.size * 2) start = FloatArray(targets.size * 2)
        for (i in targets.indices) {
            start[2 * i] = targets[i].renderX
            start[2 * i + 1] = targets[i].renderY
        }
        limit(width, height)
        return true
    }

    /** Collects how far the group can go. Runs again when an element changes its size during a drag. */
    fun limit(width: Int, height: Int) {
        minX = -Float.MAX_VALUE
        minY = -Float.MAX_VALUE
        maxX = Float.MAX_VALUE
        maxY = Float.MAX_VALUE
        for (i in targets.indices) {
            val item = targets[i]
            minX = maxOf(minX, -start[2 * i])
            minY = maxOf(minY, -start[2 * i + 1])
            maxX = minOf(maxX, width - item.drawnWidth - start[2 * i])
            maxY = minOf(maxY, height - item.drawnHeight - start[2 * i + 1])
        }
    }

    private fun gone(id: String) = id.startsWith("tapestry:") && Tapestry.registered.none { it.id == id }

    /** Moves the first target to a place and all others by the same distance. The group stops at the edge of the screen. */
    fun move(x: Float, y: Float) {
        val dx = (x - start[0]).coerceIn(minX.coerceAtMost(0f), maxX.coerceAtLeast(0f))
        val dy = (y - start[1]).coerceIn(minY.coerceAtMost(0f), maxY.coerceAtLeast(0f))
        for (i in targets.indices) targets[i].moveTo(start[2 * i] + dx, start[2 * i + 1] + dy)
    }

    fun commit() {
        for (i in targets.indices) targets[i].commitPosition()
    }

    /**
     * The element the dragged one touches, so both can become a group. Only opposite edges with a shared span count. They sit
     * [SnapAxis.GAP] apart after a snap. Center lines and corner contacts never link elements.
     */
    fun contact(others: List<EditorTarget>, horizontal: SnapAxis, vertical: SnapAxis): EditorTarget? {
        val item = targets[0]
        if (item is VanillaLayer && item.fullScreen) return null
        val x = item.renderX
        val y = item.renderY
        val right = x + item.drawnWidth
        val bottom = y + item.drawnHeight
        val snapX = horizontal.aligned(x, item.drawnWidth)
        val snapY = vertical.aligned(y, item.drawnHeight)
        for (i in others.indices.reversed()) {
            val other = others[i]
            if (other.locked) continue
            val left = other.renderX
            val top = other.renderY
            val end = left + other.drawnWidth
            val low = top + other.drawnHeight
            if (snapX && y < low && bottom > top &&
                (matches(horizontal, x, end + SnapAxis.GAP) || matches(horizontal, right, left - SnapAxis.GAP))
            ) return other
            if (snapY && x < end && right > left &&
                (matches(vertical, y, low + SnapAxis.GAP) || matches(vertical, bottom, top - SnapAxis.GAP))
            ) return other
        }
        return null
    }

    private fun matches(axis: SnapAxis, a: Float, b: Float) = abs(axis.guide - a) < axis.tolerance && abs(a - b) < axis.tolerance
}
