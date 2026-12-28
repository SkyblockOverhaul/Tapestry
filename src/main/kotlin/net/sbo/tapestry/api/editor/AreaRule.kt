package net.sbo.tapestry.api.editor

/**
 * Where in SkyBlock one element shows. Without areas it shows everywhere.
 *
 * @property only True when the element shows only in [areas], false when it shows everywhere except there.
 * @property held True when it also hides until the peek key is held.
 * @property areas Names of the areas. A name this version does not know is kept and ignored.
 */
data class AreaRule(val only: Boolean = true, val areas: Set<String> = emptySet(), val held: Boolean = false) {
    /** Takes the name of the current area. An unknown one, for example during a server switch, is null and counts as none of [areas]. */
    fun shows(area: String?): Boolean = areas.isEmpty() || (area != null && area in areas) == only
}
