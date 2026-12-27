package net.sbo.tapestry.mods

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.hud.HudSource

/** An element of another mod in the editor. Either the mod draws it or Tapestry does. */
internal sealed interface ModTarget : EditorTarget, HudSource {
    val spec: ModSpec

    companion object {
        const val EMPTY_WIDTH = 80
        const val EMPTY_HEIGHT = 20
    }
}
