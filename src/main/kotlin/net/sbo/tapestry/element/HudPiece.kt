package net.sbo.tapestry.element

/** An element the user can put above or below the others, see [HudOrder]. */
internal interface HudPiece {
    /** 0 keeps the usual order. A higher number lies above a lower one. It is the same in every context. */
    val layer: Int

    fun layerTo(value: Int)
}
