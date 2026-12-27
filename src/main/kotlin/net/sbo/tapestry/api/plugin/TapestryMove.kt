package net.sbo.tapestry.api.plugin

/** Takes over a new place of an element whose mod keeps the position, see [TapestryElement.position]. */
fun interface TapestryMove {
    /**
     * Runs for every step of a drag and after an undo, a reset or a profile switch. [x] and [y] are the left and upper edge in GUI pixels.
     * The editor allows a [scale] of 0.5 to 5.
     */
    fun move(x: Float, y: Float, scale: Float)
}
