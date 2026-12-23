package net.sbo.tapestry.editor

import net.sbo.tapestry.api.EditorTarget
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.skyblock.tablist.TabContent
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.colorInput
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.scroll
import net.sbo.weaveui.core.dsl.span

/**
 * The cards of the tab list. Drag a row to move its card, the eye hides it and the swatch colors its title.
 * A click selects the row for the style below. All widgets styles every info card at once, an own value wins over it.
 * Widgets of other islands join the list once they were seen.
 */
internal fun NodeBuilder.tabWidgets(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    val prefs = screen.settings
    val style = prefs.styles[target.editorId].orEmpty()
    val rows = TabList.rows(prefs)
    val dragged = panel.menu.draggedSection
    val selected = panel.menu.section?.takeIf { it in rows }
    div(className = "section-all" + (if (selected == null) " picked" else "") + if (style[TabList.WIDGETS].isNullOrEmpty()) "" else " set",
        title = "Style every widget at once") {
        span(className = "section-handle") { +"*" }
        span(className = "section-name") { +"All widgets" }
    }
    scroll(className = "menu-list weaveui-autohide") {
        for (key in rows) {
            val part = TabList.part(key)
            val title = TabContent.title(key)
            val shown = key !in prefs.hiddenTabWidgets
            val own = style[part]
            val state = (if (shown) " shown" else " concealed") + (if (key == dragged) " dragging" else "") + if (key == selected) " picked" else ""
            div(className = "section-row$state", id = "section-$key", key = key, title = "Drag to reorder. Click to style") {
                span(className = "section-handle") { +"::" }
                span(className = "section-name" + if (own.isNullOrEmpty()) "" else " set") { +title }
                val shared = if (key == TabContent.PLAYERS) null else style[TabList.WIDGETS]?.get(StyleProp.TITLE_COLOR.key)
                colorInput(value = StyleProp.argb(own?.get(StyleProp.TITLE_COLOR.key) ?: shared ?: TabList.serverColor(key, StyleProp.TITLE_COLOR)) ?: -1, alpha = true,
                    className = "style-color section-color",
                    onChange = { screen.restyle(target, part, StyleProp.TITLE_COLOR, StyleProp.color(it), false) })
                val hint = (if (shown) "Hide " else "Show ") + title
                button(className = "section-eye" + if (shown) " on" else "", title = hint, onClick = {
                    val hidden = screen.settings.hiddenTabWidgets
                    screen.configure(screen.settings.copy(hiddenTabWidgets = if (key in hidden) hidden - key else hidden + key))
                }) {
                    img("tapestry:icons/" + (if (shown) "eye" else "eye-off") + ".svg", className = "glyph", alt = hint)
                }
            }
        }
    }
    div(className = "section-style") {
        customize(screen, target, TabList.widgetPart(selected, style[TabList.WIDGETS].orEmpty()))
    }
}
