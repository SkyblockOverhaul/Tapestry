package net.sbo.tapestry.editor.menu.color

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.check
import net.sbo.tapestry.style.Rainbow
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Rect
import net.sbo.weaveui.core.dom.Ref
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.colorPicker
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.event.EventType

private const val WIDTH = 132f

private const val HEIGHT = 170f

private const val GAP = 2f

private const val FOLLOW_MS = 50L

internal data class ColorPopover(val choice: ColorChoice, val swatch: Ref<Element?>, val onClose: () -> Unit)

internal val colorPopover = component<ColorPopover>("ColorPopover") { popover ->
    val doc = useDocument()
    val box = useElementRef()
    fun place() = popover.swatch.current?.let { position(it.getBoundingClientRect(), doc.viewportWidth, doc.viewportHeight) }
    var place by useState(place())
    val choice = popover.choice

    useInterval(FOLLOW_MS) {
        val now = place()
        if (now != place) place = now
    }
    useDocumentEvent(EventType.MOUSEDOWN) { e ->
        if (popover.swatch.current?.contains(e.target) != true && box.current?.contains(e.target) != true) popover.onClose()
    }
    place?.let { at ->
        portal {
            div(className = "weaveui-color-popover color-choice", ref = box, style = at) {
                colorPicker(value = choice.argb, alpha = true,
                    onChange = { choice.onPick(Rainbow.of(StyleProp.color(visible(choice.argb, it)), choice.rgb), false) })
                check("RGB", choice.rgb, "Moves through all colors. The picked color sets how strong and bright they are", "color-rgb") {
                    choice.onPick(Rainbow.of(StyleProp.color(choice.argb), !choice.rgb), true)
                }
            }
        }
    }
}

/** A new tone for an invisible color shows at once. Without this it would stay invisible until the user finds the opacity slider. */
private fun visible(before: Int, picked: Int) =
    if (before ushr 24 == 0 && picked ushr 24 == 0 && picked != before) picked or (255 shl 24) else picked

/** The inline style that places the picker: below the swatch, else above it, else at the bottom of the screen. */
private fun position(anchor: Rect, width: Float, height: Float): String {
    val left = anchor.x.coerceAtMost(width - WIDTH - GAP).coerceAtLeast(GAP)
    val side = when {
        anchor.bottom + GAP + HEIGHT <= height - GAP -> "top: ${anchor.bottom + GAP}px"
        anchor.y - GAP - HEIGHT >= GAP -> "bottom: ${height - anchor.y + GAP}px"
        else -> "bottom: ${GAP}px"
    }
    return "position: fixed; left: ${left}px; $side"
}
