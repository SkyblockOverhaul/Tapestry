package net.sbo.tapestry.editor.menu.style

import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.glyph
import net.sbo.tapestry.editor.menu.color.ColorSpread
import net.sbo.tapestry.editor.menu.color.colorChoice
import net.sbo.tapestry.editor.menu.options.RowList
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.scroll
import net.sbo.weaveui.core.dsl.span

/**
 * A list to order, hide and color parts of one element, like the sections of the scoreboard. Drag a row to move it, click it to style it below
 * the list, see [RowList]. The first line styles all of them at once and an own value wins over it.
 *
 * @param all What the rows are called together, like sections.
 * @param shared Whether that first line has values.
 * @param paint Gets a new color for a row. Its last argument is false while the color is still being dragged.
 * @param spread Changes the color of a row everywhere.
 * @param style The settings below the list.
 */
internal fun NodeBuilder.styleRows(
    panel: EditorPanel,
    all: String,
    hint: String,
    shared: Boolean,
    rows: List<StyleRow>,
    paint: (key: String, color: String, done: Boolean) -> Unit,
    spread: (key: String) -> ColorSpread,
    toggle: (key: String) -> Unit,
    style: NodeBuilder.() -> Unit
) {
    val dragged = panel.menu.draggedSection
    val selected = panel.menu.section
    div(className = "section-all" + (if (rows.none { it.key == selected }) " picked" else "") + if (shared) " set" else "", title = hint) {
        span(className = "section-handle") { +"*" }
        span(className = "section-name") { +"All $all" }
    }
    scroll(className = "menu-list weaveui-autohide") {
        for (row in rows) {
            val key = row.key
            val state = (if (row.shown) " shown" else " concealed") + (if (key == dragged) " dragging" else "") + if (key == selected) " picked" else ""
            div(className = "section-row$state", id = "section-$key", key = key, title = "Drag to reorder. Click to style") {
                span(className = "section-handle") { +"::" }
                span(className = "section-name" + if (row.styled) " set" else "") { +row.title }
                colorChoice(row.color, className = "section-color", spread = spread(key)) { picked, done -> paint(key, picked, done) }
                val action = (if (row.shown) "Hide " else "Show ") + row.title
                button(className = "section-eye" + if (row.shown) " on" else "", title = action, onClick = { toggle(key) }) {
                    glyph(if (row.shown) "eye" else "eye-off", action)
                }
            }
        }
    }
    div(className = "section-style") { style() }
}
