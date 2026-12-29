package net.sbo.tapestry.data

import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import net.sbo.tapestry.api.editor.EditorSettings

/**
 * A finished HUD that comes with Tapestry. The files lie in `assets/tapestry/presets` and have the format of a shared layout.
 * @property title The name in the settings and of the profile it becomes.
 */
internal enum class Preset(val title: String, val detail: String) {
    MINIMAL("Minimal", "Bars, items and a small scoreboard around the hotbar, dark."),
    GLASS("Glass", "Like Minimal with pet and music, on real looking glass."),
    CLASSIC("Classic", "Hearts and hotbar like in Minecraft, with your SkyBlock stats.");

    /** Reads the file of this preset. The editor setup of [editor] stays, like the grid and the place of the panel. */
    fun load(editor: EditorSettings): SavedProfile {
        val id = Identifier.fromNamespaceAndPath("tapestry", "presets/${name.lowercase()}.json")
        val template = HudTemplate.read(Minecraft.getInstance().resourceManager.getResourceOrThrow(id).open().use { it.readAllBytes() })
        return SavedProfile(requireNotNull(template.editor), template.elements).inEditorOf(editor)
    }
}
