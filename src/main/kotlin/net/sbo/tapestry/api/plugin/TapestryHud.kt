package net.sbo.tapestry.api.plugin

/** Hands out the elements of one mod. A mod may keep it and add elements later. Use it on the client thread. */
interface TapestryHud {
    val active: Boolean

    /**
     * Adds a new element. Describe it with the methods of the returned [TapestryElement], it joins the HUD with the next frame while
     * Tapestry is on. An element that misses something is left out and the log says why.
     *
     * @param id Unique inside the mod and must never change because the layout is stored under it. Allowed are `a-z`, `0-9`, `_`, `-`, `.`
     *   and `/`. An element with the same id is replaced.
     * @param name What the user reads.
     */
    fun element(id: String, name: String): TapestryElement

    /** Takes an element off the HUD. Its layout stays stored, so it returns to its place when it is added again. */
    fun remove(id: String)

    /** Opens the Tapestry editor, for a button in the settings of the mod. While Tapestry is off it opens the window that turns it on. */
    fun openEditor()
}
