package net.sbo.tapestry.editor

import net.sbo.tapestry.api.EditorTarget
import net.sbo.tapestry.api.SkyBlockHud
import net.sbo.tapestry.vanilla.VanillaLayer
import kotlin.math.abs

internal fun Groups.members(id: String): List<String>? {
    for (i in indices) if (id in this[i]) return this[i]
    return null
}

internal fun Groups.detach(id: String): Groups {
    val old = members(id) ?: return this
    val rest = old - id
    return filterNot { it === old } + listOfNotNull(rest.takeIf { it.size > 1 })
}

internal fun Groups.join(a: String, b: String): Groups {
    val first = members(a)
    val second = members(b)
    if (first != null && first === second) return this
    val joined = (first ?: listOf(a)) + (second ?: listOf(b))
    return filterNot { it === first || it === second } + listOf(joined)
}

/** Collect member offsets and travel limits once per gesture. Moving costs one indexed pass and no snapshots. */
internal class GroupMove {
    val targets = ArrayList<EditorTarget>()
    private var start = FloatArray(0)
    private var minX = 0f
    private var maxX = 0f
    private var minY = 0f
    private var maxY = 0f

    fun begin(target: EditorTarget, members: List<String>?, items: List<EditorTarget>, width: Int, height: Int): Boolean {
        targets.clear()
        targets.add(target)
        if (members != null) {
            for (id in members) {
                if (id == target.editorId || id == SkyBlockHud.mergedOverflow?.editorId) continue
                val other = items.firstOrNull { it.editorId == id } ?: return false
                if (other.locked || other.hidden) return false
                targets.add(other)
            }
        }
        if (start.size < targets.size * 2) start = FloatArray(targets.size * 2)
        minX = -Float.MAX_VALUE
        minY = -Float.MAX_VALUE
        maxX = Float.MAX_VALUE
        maxY = Float.MAX_VALUE
        for (i in targets.indices) {
            val item = targets[i]
            start[2 * i] = item.renderX
            start[2 * i + 1] = item.renderY
            minX = maxOf(minX, -item.renderX)
            minY = maxOf(minY, -item.renderY)
            maxX = minOf(maxX, width - item.drawnWidth - item.renderX)
            maxY = minOf(maxY, height - item.drawnHeight - item.renderY)
        }
        return true
    }

    fun move(x: Float, y: Float) {
        val dx = (x - start[0]).coerceIn(minX.coerceAtMost(0f), maxX.coerceAtLeast(0f))
        val dy = (y - start[1]).coerceIn(minY.coerceAtMost(0f), maxY.coerceAtLeast(0f))
        for (i in targets.indices) targets[i].moveTo(start[2 * i] + dx, start[2 * i + 1] + dy)
    }

    fun commit() {
        for (i in targets.indices) targets[i].commitPosition()
    }

    /**
     * Only opposite edges with a shared span count. They sit [SnapAxis.GAP] apart after a snap.
     * Center lines and corner contacts never link elements.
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
                (matches(horizontal.guide, x, end + SnapAxis.GAP) || matches(horizontal.guide, right, left - SnapAxis.GAP))
            ) return other
            if (snapY && x < end && right > left &&
                (matches(vertical.guide, y, low + SnapAxis.GAP) || matches(vertical.guide, bottom, top - SnapAxis.GAP))
            ) return other
        }
        return null
    }

    private fun matches(line: Float, a: Float, b: Float) = abs(line - a) < 0.01f && abs(a - b) < 0.01f
}
