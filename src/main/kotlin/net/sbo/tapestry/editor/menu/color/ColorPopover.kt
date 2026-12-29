package net.sbo.tapestry.editor.menu.color

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.check
import net.sbo.tapestry.style.Rainbow
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.colorPicker
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.event.EventType
import net.sbo.weaveui.core.event.MouseEvent

private const val WIDTH = 132f

private const val HEIGHT = 184f

private const val FOLLOW_MS = 50L

internal data class ColorPopover(val choice: ColorChoice, val swatch: Ref<Element?>, val onClose: () -> Unit)

internal val colorPopover = component<ColorPopover>("ColorPopover") { popover ->
    val doc = useDocument()
    val box = useElementRef()
    fun place() = popover.swatch.current?.let { popoverPlace(it.getBoundingClientRect(), WIDTH, HEIGHT, doc.viewportWidth, doc.viewportHeight) }
    var place by useState(place())
    val choice = popover.choice
    val spread = choice.spread
    val uses by useStateLazy { spread?.uses(choice.color) ?: 0 }
    val rest = useRef(ColorRest(choice.color, spread?.always == true)).current
    var everywhere by useState(rest.everywhere)
    val fresh = useRef(true)

    fun pick(color: String, commit: Boolean) {
        val from = if (spread == null) null else rest.pick(color)
        if (spread == null || from == null) return choice.onPick(color, commit)
        spread.pick(from, color, fresh.current, commit)
        fresh.current = false
    }

    /** The color can already be another one than the one the other places still have. */
    fun switch() {
        val from = rest.switch(choice.color)
        everywhere = rest.everywhere
        fresh.current = true
        if (from == null || spread == null) return
        spread.pick(from, choice.color, true, false)
        fresh.current = false
    }

    useEffect { onCleanup { if (spread?.always == true) spread.close() } }

    useInterval(FOLLOW_MS) {
        val now = place()
        if (now != place) place = now
    }
    useDocumentEvent(EventType.MOUSEDOWN) { e ->
        if (((e as? MouseEvent)?.button != 0 || popover.swatch.current?.contains(e.target) != true) && box.current?.contains(e.target) != true) popover.onClose()
    }
    place?.let { at ->
        portal {
            div(className = "weaveui-color-popover color-choice", ref = box, style = at) {
                colorPicker(value = choice.argb, alpha = spread?.always != true,
                    onChange = { pick(Rainbow.of(StyleProp.color(visible(choice.argb, it)), choice.rgb), false) })
                check("RGB", choice.rgb, "Moves through all colors. The picked color sets how strong and bright they are", "color-rgb") {
                    pick(Rainbow.of(StyleProp.color(choice.argb), !choice.rgb), true)
                }
                if (uses > 1 && spread?.always == false) check("Everywhere ($uses)", everywhere,
                    "Changes this color in every place that has it. Each one keeps its opacity", "color-rgb") { switch() }
            }
        }
    }
}

/** A new tone for an invisible color shows at once. Without this it would stay invisible until the user finds the opacity slider. */
private fun visible(before: Int, picked: Int) =
    if (before ushr 24 == 0 && picked ushr 24 == 0 && picked != before) picked or (255 shl 24) else picked
