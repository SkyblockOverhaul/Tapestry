package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.menuIcon
import net.sbo.tapestry.editor.menu.color.StyleColors
import net.sbo.tapestry.editor.menu.color.popoverPlace
import net.sbo.tapestry.editor.toggled
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.scroll
import net.sbo.weaveui.core.dsl.span
import net.sbo.weaveui.core.event.EventType
import net.sbo.weaveui.core.event.MouseEvent

private const val WIDTH = 210f
private const val ROW = 17
private const val MOST_ROWS = 8
private const val HEAD = 30

/** @property button Opens and closes the list by itself, so a left press on it is not outside. */
internal data class ColorUses(val panel: EditorPanel, val tone: String, val anchor: Ref<Element?>, val button: Ref<Element?>, val onClose: () -> Unit)

/** Lists where a color is used. A click on a place opens its setting and the eye takes the place out of the list of colors. */
internal val colorUses = component<ColorUses>("ColorUses") { uses ->
    val doc = useDocument()
    val box = useElementRef()
    val screen = uses.panel.screen
    val hidden = screen.settings.hiddenColors
    val places = StyleColors.places(screen.settings.styles, uses.tone).map { ColorPlace.of(uses.panel, it) }
    val ids = places.map { it.id }
    val none = hidden.containsAll(ids)

    fun hide(next: Set<String>) = screen.configure(screen.settings.copy(hiddenColors = next))
    useDocumentEvent(EventType.MOUSEDOWN) { e ->
        if (((e as? MouseEvent)?.button != 0 || uses.button.current?.contains(e.target) != true) && box.current?.contains(e.target) != true) uses.onClose()
    }
    val anchor = uses.anchor.current?.getBoundingClientRect() ?: return@component
    val list = minOf(places.size, MOST_ROWS) * ROW
    portal {
        div(className = "weaveui-color-popover color-choice color-uses", ref = box,
            style = popoverPlace(anchor, WIDTH, (list + HEAD).toFloat(), doc.viewportWidth, doc.viewportHeight) + "; width: ${WIDTH}px") {
            div(className = "color-uses-head") {
                span(className = "help-label") { +if (places.size == 1) "Used once" else "Used ${places.size} times" }
                chip(if (none) "Show all" else "Hide all", hint = "Hidden places keep their color when you change it here or everywhere") { hide(if (none) hidden - ids.toSet() else hidden + ids) }
            }
            scroll(className = "color-places", style = "height: ${list}px;") {
                for (place in places) {
                    val away = place.id in hidden
                    div(className = "color-place" + if (away) " concealed" else "", key = place.id) {
                        button(className = "color-place-open", disabled = place.open == null,
                            title = if (place.open == null) "This is off right now. Its color is kept" else "Open this setting", onClick = { place.open?.invoke() }) {
                            span(className = "color-place-name") { +place.element }
                            span(className = "result-place") { +place.setting }
                        }
                        menuIcon(if (away) "eye-off" else "eye", if (away) "Show it in the list of colors again" else "Hide this place. It keeps its color when the others change") {
                            hide(hidden.toggled(place.id))
                        }
                    }
                }
            }
        }
    }
}
