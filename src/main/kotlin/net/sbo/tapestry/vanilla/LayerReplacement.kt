package net.sbo.tapestry.vanilla

import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.StylePart

/**
 * A custom version of one vanilla layer, like the crosshair or the hotbar.
 * The layer menu offers to turn it on. While it is on the layer shows its [parts] as style tabs and a way back to vanilla.
 */
internal interface LayerReplacement {
    val enabled: Boolean
    val parts: List<StylePart>

    /** [settings] with the replacement turned on or off. */
    fun toggle(settings: EditorSettings, on: Boolean): EditorSettings

    fun configure(settings: EditorSettings)

    fun release()
}
