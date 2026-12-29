package net.sbo.tapestry.editor.panel

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.weaveui.core.dom.Element

/**
 * Scrolls the lists of the panel and of the element menu to a row. A row only has its final place after the next layout, so the functions
 * here note a wish and [afterLayout] fulfills it.
 */
internal class PanelScroll(private val panel: EditorPanel) {
    var revealSelector: String? = null
    var revealRow = false
    var revealTemplate = false
    private var anchor: String? = null
    private var anchorY = 0f

    private fun row(list: Element, id: String): Element? {
        val children = list.children
        for (i in children.indices) {
            val child = children[i] as? Element ?: continue
            if (child.id == id) return child
        }
        return null
    }

    /** Keeps the row of an element at its place on the screen while the list around it changes. */
    fun hold(target: EditorTarget) {
        val list = panel.screen.root.document.body.querySelector("#elements")
        val item = list?.let { row(it, target.editorId) }
        if (item != null) {
            anchor = target.editorId
            anchorY = item.getBoundingClientRect().y
            revealSelector = null
        }
    }

    fun afterLayout() {
        val menu = panel.menu
        val screen = panel.screen
        if (menu.showPicker && reveal(".style-list", ".image-picker")) menu.showPicker = false
        if (revealRow && reveal(".menu-list", ".picked")) revealRow = false
        if (revealTemplate && reveal(".help-body", ".template-controls")) revealTemplate = false
        if (panel.frame.collapsed || panel.dragging || anchor == null && revealSelector == null) return
        val list = screen.root.document.body.querySelector("#elements") ?: return
        val id = anchor
        if (id != null) {
            anchor = null
            val item = row(list, id) ?: return
            list.scrollTop += item.getBoundingClientRect().y - anchorY
            return
        }
        val selector = revealSelector ?: return
        revealSelector = null
        show(list, list.querySelector(selector) ?: return)
    }

    /** False while the row does not exist yet. */
    private fun reveal(list: String, row: String): Boolean {
        val view = panel.screen.root.document.body.querySelector(list) ?: return false
        show(view, view.querySelector(row) ?: return false)
        return true
    }

    private fun show(list: Element, row: Element) {
        val view = list.getBoundingClientRect()
        val bounds = row.getBoundingClientRect()
        if (bounds.y >= view.y && bounds.bottom <= view.bottom) return
        val delta = bounds.y - view.y - ((view.height - bounds.height) * 0.5f).coerceAtLeast(0f)
        list.scrollTop = (list.scrollTop + delta).coerceIn(0f, list.maxScrollTop)
    }
}
