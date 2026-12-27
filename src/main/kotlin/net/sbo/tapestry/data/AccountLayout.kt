package net.sbo.tapestry.data

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.HudLayout

/**
 * Everything that is stored for one account. The current profile stays in the original fields so existing accounts need no conversion.
 * @property profiles The names and the other profiles. Null in a layout that never had a second one.
 */
internal data class AccountLayout(
    val editor: EditorSettings,
    val elements: Map<String, HudLayout>,
    val profiles: ProfileIndex? = null
) {
    val index get() = profiles ?: ProfileIndex()

    /**
     * Makes another profile the current one and puts the old one to the others.
     * @param create True makes a new profile as a copy of the current one. The name must be free then. Otherwise it must exist.
     * @param automatic True for a switch by the island. The profile the user picked stays the fallback for unbound islands.
     */
    fun switch(name: String, create: Boolean = false, automatic: Boolean = false): AccountLayout {
        val state = index
        if (name == state.current) return this
        require(ProfileIndex.valid(name))
        val current = SavedProfile(editor, elements)
        val target = if (create) {
            require(name !in state.others)
            current
        } else state.others.getValue(name)
        val next = state.copy(
            current = name,
            fallback = if (automatic) state.fallback else name,
            others = state.others - name + (state.current to current)
        )
        return AccountLayout(target.editor, target.elements, next)
    }
}
