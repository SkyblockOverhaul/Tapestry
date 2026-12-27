package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.data.Preset
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button

/** The finished HUDs of Tapestry. Each one becomes a new profile, so the HUD of the user is never touched. */
internal fun NodeBuilder.presetOptions(screen: HudEditorScreen) {
    for (preset in Preset.entries) setting(preset.title, preset.detail) {
        button(className = "help-close", title = "Adds it as a new profile. Your current one stays", onClick = {
            val names = Tapestry.profiles.names
            val name = generateSequence(1) { it + 1 }.map { if (it == 1) preset.title else "${preset.title} $it" }.first { it !in names }
            Tapestry.switchProfile(name, create = true, imported = preset.load(screen.settings))
        }) { +"Use" }
    }
}
