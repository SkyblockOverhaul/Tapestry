package net.sbo.tapestry.vanilla

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.style.StylePart

/** A custom version of one vanilla layer, like the crosshair or the hotbar. */
internal interface LayerReplacement {
    val enabled: Boolean
    val parts: List<StylePart>

    /** Draws in place of the vanilla layer. Null when a mixin does that, like for the crosshair and the chat. */
    val element: HudElement? get() = null

    fun toggle(settings: EditorSettings, on: Boolean): EditorSettings

    fun configure(settings: EditorSettings)

    fun release()
}
