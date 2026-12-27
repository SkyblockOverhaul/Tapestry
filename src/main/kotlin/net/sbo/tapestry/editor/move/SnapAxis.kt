package net.sbo.tapestry.editor.move

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Snaps the dragged element on one axis. A drag calls [begin] once, [add] once per other element and [resolve] for every step. After that
 * [guide], [spaced] and the gaps tell what to draw. The buffers only grow at the start of a drag, so moving allocates nothing.
 *
 * Every line says which own edge may snap to it: start, center or end. The screen gives its edges and its middle. Each other element gives
 * five lines: its start, its center, its end and two more [GAP] pixels outside of its edges, which place an element next to it. These
 * neighbor lines count only when both elements overlap on the other axis.
 *
 * Distances are measured in screen pixels, so the pull feels the same at every GUI scale. A center match reaches further and wins a tie,
 * so centering is easy to hit. A held line is kept until the element moves further away than the release distance.
 *
 * Equal spacing works like in design tools and only looks at elements in the same row. Between two neighbors the element snaps to the
 * middle so both gaps match. Next to a pair its gap matches the gap of that pair.
 */
internal class SnapAxis {
    /** The snap lines: their place, which own edges may snap to them and which element they come from, -1 for the screen. */
    private var lines = FloatArray(0)
    private var masks = IntArray(0)
    private var owners = IntArray(0)
    private var from = FloatArray(0)
    private var to = FloatArray(0)
    private var count = 0
    private var added = 0
    private var middle = 0f
    private var origin = 0f
    private var reach = 0f
    private var release = 0f

    var tolerance = 0.01f
        private set

    /** The index of the line that holds the element, -1 for none and [SPACED] for equal gaps. */
    private var held = -1

    /** The own edge on the held line: 0 start, 1 center, 2 end. */
    private var edge = 0

    val guide get() = if (held < 0) Float.NaN else lines[held]
    val spaced get() = held == SPACED
    var gapStart = 0f
        private set
    var gapEnd = 0f
        private set
    var nextStart = 0f
        private set
    var nextEnd = 0f
        private set

    private var spacing = 0f
    private var closest = 0f
    val centered get() = held >= 0 && lines[held] == middle

    /**
     * Starts a drag and forgets the elements of the last one. All sizes are in GUI pixels.
     *
     * @param candidates How many elements [add] will be called for at most.
     * @param unit The size of one screen pixel.
     */
    fun begin(screen: Int, candidates: Int, unit: Float, middle: Float = screen / 2f) {
        val required = SCREEN + candidates * PER
        if (lines.size < required) {
            lines = FloatArray(required)
            masks = IntArray(required)
            owners = IntArray(required)
        }
        if (from.size < candidates) {
            from = FloatArray(candidates)
            to = FloatArray(candidates)
        }
        reach = (SNAP_PIXELS * unit).coerceAtLeast(MIN_REACH)
        release = (RELEASE_PIXELS * unit).coerceAtLeast(MIN_REACH + 1f)
        this.middle = middle
        origin = middle
        tolerance = unit * 0.5f + 0.01f
        count = 0
        added = 0
        held = -1
        line(0f, START, -1)
        line(middle, START or CENTER or END, -1)
        line(screen.toFloat(), END, -1)
    }

    private fun line(at: Float, mask: Int, owner: Int) {
        lines[count] = at
        masks[count] = mask
        owners[count] = owner
        count++
    }

    /**
     * Adds the lines of one other element. Its center counts as the screen center when both are at most a pixel apart, like a hotbar whose
     * selection frame sticks out on one side. Else two almost equal lines would compete and the wrong one could win.
     */
    fun add(start: Float, size: Float) {
        val owner = added++
        val own = start + size * 0.5f
        from[owner] = start
        to[owner] = start + size
        line(start - GAP, END or NEAR, owner)
        line(start, START or END, owner)
        line(if (abs(own - middle) <= 1f) middle else own, CENTER, owner)
        line(start + size, START or END, owner)
        line(start + size + GAP, START or NEAR, owner)
    }

    private fun overlaps(owner: Int, cross: Float, span: Float, other: SnapAxis) =
        owner >= 0 && cross < other.to[owner] + GAP && cross + span > other.from[owner] - GAP

    private fun usable(index: Int, cross: Float, span: Float, other: SnapAxis) =
        masks[index] and NEAR == 0 || overlaps(owners[index], cross, span, other)

    /**
     * Where the left or upper edge of the element goes on this axis, in GUI pixels.
     *
     * @param start The left or upper edge the mouse asks for.
     * @param cross The place of the element on the other axis.
     * @param span Its size on the other axis.
     * @param other The other axis, which knows where the added elements lie there.
     * @param grid Falls back to the grid when no line holds the element.
     * @param gridOnly Leaves only the lines of the screen and the grid.
     */
    fun resolve(start: Float, size: Float, cross: Float, span: Float, other: SnapAxis, snap: Boolean, grid: Boolean, gridOnly: Boolean): Float {
        val half = size * 0.5f
        val limit = if (gridOnly) SCREEN else count
        if (snap && !gridOnly && held == SPACED && space(start, size, cross, span, other, release)) return spacing
        if (snap && held in 0 until limit && usable(held, cross, span, other) &&
            abs(start + edge * half - lines[held]) < release && !centerCloser(start, half)
        ) {
            return lines[held] - edge * half
        }
        held = -1
        if (snap) {
            var best = Float.MAX_VALUE
            for (i in 0 until limit) {
                val mask = masks[i]
                if (mask and NEAR != 0 && !overlaps(owners[i], cross, span, other)) continue
                for (j in 0..2) {
                    if (mask and (1 shl j) == 0) continue
                    val distance = abs(start + j * half - lines[i])
                    val pull = if (j == 1) reach * CENTER_BONUS else reach
                    if (distance >= pull) continue
                    val score = distance / pull
                    if (score < best) {
                        best = score
                        held = i
                        edge = j
                    }
                }
            }
            if (!gridOnly && space(start, size, cross, span, other, if (held >= 0) best * reach else reach)) {
                held = SPACED
                return spacing
            }
            if (held >= 0) return lines[held] - edge * half
        }
        return if (grid) origin + ((start - origin) / GRID).roundToInt() * GRID else start
    }

    /**
     * True when the screen center pulls more than the held line. A small element like the crosshair reaches the center line
     * with its edge first and would never leave that hold again.
     */
    private fun centerCloser(start: Float, half: Float): Boolean {
        if (held == MIDDLE && edge == 1) return false
        val distance = abs(start + half - middle)
        return distance < reach * CENTER_BONUS && distance < abs(start + edge * half - lines[held])
    }

    /**
     * Finds the closest equal spacing position within [limit] of [start]. Only neighbors in the same row count.
     * Two neighbors with nothing between them give three positions: the middle, after the right one and before the left one.
     */
    private fun space(start: Float, size: Float, cross: Float, span: Float, other: SnapAxis, limit: Float): Boolean {
        closest = limit
        var found = false
        for (i in 0 until added) {
            if (!overlaps(i, cross, span, other)) continue
            for (j in 0 until added) {
                if (j == i || !overlaps(j, cross, span, other)) continue
                val gap = from[j] - to[i]
                if (gap < 1f || !adjacent(i, j, cross, span, other)) continue
                val middle = (to[i] + from[j] - size) * 0.5f
                if (middle >= to[i] + 1f && consider(start, middle)) {
                    found = true
                    gaps(to[i], middle, middle + size, from[j])
                }
                val after = to[j] + gap
                if (consider(start, after)) {
                    found = true
                    gaps(to[i], from[j], to[j], after)
                }
                val before = from[i] - gap - size
                if (consider(start, before)) {
                    found = true
                    gaps(before + size, from[i], to[i], from[j])
                }
            }
        }
        return found
    }

    private fun adjacent(left: Int, right: Int, cross: Float, span: Float, other: SnapAxis): Boolean {
        for (k in 0 until added) {
            if (k == left || k == right || !overlaps(k, cross, span, other)) continue
            if (from[k] >= to[left] && to[k] <= from[right]) return false
        }
        return true
    }

    private fun consider(start: Float, value: Float): Boolean {
        val distance = abs(start - value)
        if (distance >= closest) return false
        closest = distance
        spacing = value
        return true
    }

    private fun gaps(a: Float, b: Float, c: Float, d: Float) {
        gapStart = a
        gapEnd = b
        nextStart = c
        nextEnd = d
    }

    /** True when the element really lies on its held line. It may not, when its group stopped at the screen edge. False for equal gaps. */
    fun aligned(start: Float, size: Float) = held >= 0 && abs(start + edge * size * 0.5f - guide) < tolerance

    companion object {
        const val GRID = 10
        const val GAP = 2f
        private const val SCREEN = 3
        private const val MIDDLE = 1
        private const val PER = 5

        /** Bits of a line: the own edges that may snap to it. [NEAR] marks a line beside an element. */
        private const val START = 1
        private const val CENTER = 2
        private const val END = 4
        private const val NEAR = 8
        private const val SPACED = -2
        private const val SNAP_PIXELS = 7f
        private const val RELEASE_PIXELS = 11f
        private const val MIN_REACH = 1.5f
        private const val CENTER_BONUS = 1.5f
    }
}
