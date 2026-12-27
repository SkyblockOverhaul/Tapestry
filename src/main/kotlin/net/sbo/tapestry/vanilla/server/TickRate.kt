package net.sbo.tapestry.vanilla.server

/**
 * Works out the ticks per second of a server from its last [WINDOW] time packets. A server sends one every 20 ticks. The network thread adds
 * packets while the game thread reads.
 */
internal class TickRate {
    private val ticks = LongArray(WINDOW)
    private val nanos = LongArray(WINDOW)
    private var size = 0
    private var next = 0
    private var lastTime = 0L
    private var lastNanos = 0L
    private var started = false

    /** Adds one time packet that arrived at [now] nanoseconds. A server that sends a strange game time counts as 20 ticks. */
    @Synchronized
    fun add(gameTime: Long, now: Long) {
        val passed = now - lastNanos
        val delta = gameTime - lastTime
        if (started) {
            val known = delta in 1..MAX_TICKS
            if (!known && passed < SHORTEST) return
            ticks[next] = if (known) delta else PACKET_TICKS
            nanos[next] = passed
            next = (next + 1) % WINDOW
            if (size < WINDOW) size++
        }
        started = true
        lastTime = gameTime
        lastNanos = now
    }

    /**
     * Tenths of ticks per second from 0 to 200, or -1 before the second packet. While an expected packet is late the rate falls, so a server
     * that hangs does not keep its old value.
     */
    @Synchronized
    fun tenths(now: Long): Int {
        if (size == 0) return -1
        var allTicks = 0L
        var allNanos = 0L
        for (i in 0 until size) {
            allTicks += ticks[i]
            allNanos += nanos[i]
        }
        val measured = allTicks * TENTHS / allNanos.coerceAtLeast(1)
        val late = (allTicks + PACKET_TICKS) * TENTHS / (allNanos + now - lastNanos).coerceAtLeast(1)
        return Math.round(minOf(measured, late, MAX_TENTHS)).toInt()
    }

    @Synchronized
    fun reset() {
        size = 0
        next = 0
        started = false
    }

    private companion object {
        const val WINDOW = 5
        const val PACKET_TICKS = 20L
        const val MAX_TICKS = 200L
        const val MAX_TENTHS = 200.0
        const val TENTHS = 1e10

        /** A packet with a strange game time that comes earlier than this is an extra one, like after a join. */
        const val SHORTEST = 500_000_000L
    }
}
