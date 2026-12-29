package net.sbo.tapestry.library.font

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The sizes the letters are drawn in, as screen pixels per text pixel. A new size counts after it was in use for a few ticks. An animation
 * passes many sizes and borrows the nearest one instead. When all places are taken, the size that is unused the longest makes room.
 *
 * @param freed Gets a place whose pictures belong to an old size now.
 */
internal class GlyphScales(base: Float, private val freed: (Int) -> Unit = {}) {
    private val sizes = IntArray(MAX)
    private val used = IntArray(MAX)
    private val waiting = HashMap<Int, Int>()
    private var tick = 0
    private var count = 1

    private var changes = 0

    /** The atlas keeps the pictures of old sizes, so after many of them a new font is due. */
    val stale get() = changes >= MAX_CHANGES

    init {
        sizes[0] = key(base)
    }

    operator fun get(slot: Int) = sizes[slot] / STEPS

    fun exact(slot: Int, scale: Float) = sizes[slot] == key(scale)

    fun next() {
        tick++
        if (waiting.isNotEmpty()) waiting.values.removeIf { tick - it > FORGET_TICKS }
    }

    fun slot(scale: Float): Int {
        val key = key(scale)
        var nearest = 0
        for (i in 0 until count) if (abs(sizes[i] - key) < abs(sizes[nearest] - key)) nearest = i
        if (sizes[nearest] != key) {
            if (tick - (waiting.putIfAbsent(key, tick) ?: tick) < STEADY_TICKS) return nearest
            val far = abs(sizes[nearest] - key) * CLOSE > key
            val place = place(if (far) IDLE_TICKS else UNUSED_TICKS) ?: return nearest
            waiting.remove(key)
            nearest = place
            sizes[nearest] = key
        }
        used[nearest] = tick
        return nearest
    }

    /** The first place is the size of the GUI and always stays. Null while every size was in use within the last [ticks]. */
    private fun place(ticks: Int): Int? {
        if (count < MAX) return count++
        val oldest = (1 until MAX).minBy { used[it] }
        if (tick - used[oldest] <= ticks) return null
        changes++
        freed(oldest)
        return oldest
    }

    companion object {
        const val MAX = 48
        const val MAX_CHANGES = 200
        const val STEADY_TICKS = 2
        const val UNUSED_TICKS = 600

        /** Enough for a size that no other one comes close to, like the one of a title. Borrowed letters would look torn. */
        const val IDLE_TICKS = 40

        /** Up to one part in this many another size is a good stand-in. */
        private const val CLOSE = 32
        private const val FORGET_TICKS = 10
        private const val STEPS = 256f
        private const val SMALLEST = 0.5f
        private const val LARGEST = 24f

        private fun key(scale: Float) = (scale.coerceIn(SMALLEST, LARGEST) * STEPS).roundToInt()
    }
}
