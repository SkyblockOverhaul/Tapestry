package net.sbo.tapestry.data

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.HudLayout

internal data class SavedProfile(val editor: EditorSettings, val elements: Map<String, HudLayout>) {
    /** For a layout from somewhere else. The setup of the own editor stays, like the grid, the tour and the place of the panel. */
    fun inEditorOf(own: EditorSettings) = copy(editor = editor.withEditorOf(own).copy(sbo = true, vanilla = true))

    companion object {
        fun blank(editor: EditorSettings) = SavedProfile(EditorSettings().withEditorOf(editor), emptyMap())
    }
}
