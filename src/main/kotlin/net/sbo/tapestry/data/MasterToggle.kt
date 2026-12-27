package net.sbo.tapestry.data

/** Tells if Tapestry is active right now. It turns on only once the layout is loaded. */
internal object MasterToggle {
    /** Counts the calls of [reset]. A read that started under another number is out of date. */
    var generation = 0L
        private set

    var enabled = false
        private set

    fun reset() {
        generation++
        enabled = false
    }

    fun activate() {
        enabled = true
    }
}
