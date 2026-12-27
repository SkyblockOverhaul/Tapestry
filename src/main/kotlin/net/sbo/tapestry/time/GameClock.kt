package net.sbo.tapestry.time

/** Milliseconds that only run forward, so a corrected system time never freezes an animation or the chat. */
internal object GameClock {
    private val start = System.nanoTime()

    /** Milliseconds since the first use. Never 0, because that means not yet. */
    fun now(): Long = (System.nanoTime() - start) / 1_000_000L + 1L
}
