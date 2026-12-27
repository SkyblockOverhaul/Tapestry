package net.sbo.tapestry.data

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.HudLayout

internal data class SavedProfile(val editor: EditorSettings, val elements: Map<String, HudLayout>) {
    companion object {
        fun blank(editor: EditorSettings) = SavedProfile(EditorSettings().withEditorOf(editor), emptyMap())
    }
}
