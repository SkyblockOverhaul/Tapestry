package net.sbo.tapestry.element.free

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.div

private const val FRAME_WIDTH = 120
private const val FRAME_HEIGHT = 40

/**
 * Free frames, like a dark strip behind the hotbar. They draw right after the screen effects, so every other element lies on top. Elements
 * move together with a frame through a group, so frames need no own parent link.
 */
internal object CustomFrames : FreeElements("tapestry:frame-", "Frame", FRAME_WIDTH, FRAME_HEIGHT, listOf(
    Looks.frame(StyleProp.ELEMENT_NAME to "", StyleProp.BOX_WIDTH to FRAME_WIDTH.toString(), StyleProp.BOX_HEIGHT to FRAME_HEIGHT.toString(), blurs = true)
)) {
    override fun ids(settings: EditorSettings) = settings.frames
    override fun with(settings: EditorSettings, ids: List<String>) = settings.copy(frames = ids)

    override fun build(element: WeaveUIElement) {
        val css = element.look.css(Looks.FRAME)
        element.update { div(className = "free-frame", style = "width: ${FRAME_WIDTH}px; height: ${FRAME_HEIGHT}px; $css", key = element.look.revision) }
    }
}
