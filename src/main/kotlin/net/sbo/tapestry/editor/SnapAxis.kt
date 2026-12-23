package net.sbo.tapestry.editor

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * One instance per axis. Buffers only grow at drag start. Movement uses primitive values.
 *
 * Every line says which own edge may snap to it: start, center or end.
 * The screen gives its edges and its middle. Each other element gives five lines.
 * Its start and end align with own start and end. Its center aligns with own center.
 * Two more lines sit [GAP] pixels outside its edges. They place an element next to it with a small gap.
 * These neighbor lines count only when both elements overlap on the other axis.
 *
 * Distances are measured in screen pixels, so the pull feels the same at every GUI scale.
 * A center match reaches further and wins a tie, so centering is easy to hit.
 * A held line is kept until the element moves further away than the release distance.
 *
 * Equal spacing works like in design tools. It only looks at elements that share a row with the dragged one.
 * Between two neighbors the element snaps to the middle so both gaps match.
 * Next to a pair it snaps so its gap matches the gap of that pair. [spaced] and the gap fields describe the match.
 * Candidates are computed from the stored extents on every move. Nothing is allocated.
 */
internal class SnapAxis {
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
    private var held = -1
    private var edge = 0
    val guide get() = if (held < 0) Float.NaN else lines[held]

    /** True while an equal spacing match holds the element. The two gaps are [gapStart] to [gapEnd] and [nextStart] to [nextEnd]. */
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

    /** True while the element is held on the middle of the screen. */
    val centered get() = held >= 0 && lines[held] == middle

    /** [unit] is the size of one screen pixel in GUI pixels. [middle] is the exact center of the screen. */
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
        origin = center(screen).toFloat()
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
     * One other element. Its center counts as the screen center when both are at most a pixel apart, like a hotbar whose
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

    /** True when the element at [cross] with [span] on the other axis overlaps candidate [owner] there. */
    private fun overlaps(owner: Int, cross: Float, span: Float, other: SnapAxis) =
        owner >= 0 && cross < other.to[owner] + GAP && cross + span > other.from[owner] - GAP

    private fun usable(index: Int, cross: Float, span: Float, other: SnapAxis) =
        masks[index] and NEAR == 0 || overlaps(owners[index], cross, span, other)

    /** [cross] and [span] place the element on the other axis. [other] is that axis. */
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

    /** True when no other element of the row lies between [left] and [right]. */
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

    fun aligned(start: Float, size: Float) = held >= 0 && abs(start + edge * size * 0.5f - guide) < 0.01f

    companion object {
        const val GRID = 10

        /**
         * The pixel column of the screen center for the grid. Minecraft draws the crosshair at (size - 15) / 2 and its middle
         * pixel is (size - 1) / 2. The center lines themselves sit on the exact center instead.
         */
        fun center(size: Int) = (size - 1) / 2

        /** The pixel column of a guide. The exact screen center maps to [center]. */
        fun column(guide: Float, size: Int) =
            (if (guide == size / 2f) center(size) else guide.roundToInt()).coerceIn(0, size - 1)

        /** Space in GUI pixels between two elements placed next to each other. */
        const val GAP = 2f
        private const val SCREEN = 3

        /** Index of the screen center among the [SCREEN] lines. */
        private const val MIDDLE = 1
        private const val PER = 5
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
