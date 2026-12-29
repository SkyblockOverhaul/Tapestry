package net.sbo.tapestry.api.editor

/**
 * Where in SkyBlock one element shows. Without areas it shows everywhere.
 *
 * @property only True when the element shows only in [areas], false when it shows everywhere except there.
 * @property held True when this element uses a visibility shortcut.
 * @property key Input name for this element. An empty name leaves it visible. Null marks a layout from before individual keys.
 * @property toggle True to switch visibility on each press instead of holding the key.
 * @property areas Names of the areas. A name this version does not know is kept and ignored.
 */
data class AreaRule(
    val only: Boolean = true,
    val areas: Set<String> = emptySet(),
    val held: Boolean = false,
    val key: String? = null,
    val toggle: Boolean = false
) {
    @Deprecated("For older hosts", level = DeprecationLevel.HIDDEN)
    constructor(only: Boolean = true, areas: Set<String> = emptySet(), held: Boolean = false) : this(only, areas, held, null, false)

    @Deprecated("For older hosts", level = DeprecationLevel.HIDDEN)
    fun copy(only: Boolean = this.only, areas: Set<String> = this.areas, held: Boolean = this.held) = AreaRule(only, areas, held, key, toggle)

    /** Takes the name of the current area. An unknown one, for example during a server switch, is null and counts as none of [areas]. */
    fun shows(area: String?): Boolean = areas.isEmpty() || (area != null && area in areas) == only
}
