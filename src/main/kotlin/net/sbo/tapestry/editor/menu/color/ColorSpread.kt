package net.sbo.tapestry.editor.menu.color

import net.sbo.tapestry.api.editor.HudEditorScreen

/**
 * Lets a color picker change its color everywhere at once.
 *
 * @property place Where the picker belongs to, or null when it is only for the color itself.
 */
internal class ColorSpread(private val screen: HudEditorScreen, private val place: StyleColors.Place? = null, private val onClose: () -> Unit = {}, private val onPick: (String) -> Unit = {}) {
    val always get() = place == null

    fun uses(color: String) = StyleColors.uses(screen.settings.styles, color, place, screen.settings.hiddenColors)

    /** @param fresh True for the first pick, which starts a new undo step. */
    fun pick(from: String, to: String, fresh: Boolean, commit: Boolean) {
        screen.styleEdits.recolor(from, to, place, fresh, commit)
        onPick(to)
    }

    fun close() {
        screen.finishStyle()
        onClose()
    }
}
