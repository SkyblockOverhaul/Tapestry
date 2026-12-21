package net.sbo.tapestry.data

/** A generation invalidates pending reads when the user switches accounts or disables Tapestry. */
internal object MasterToggle {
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
