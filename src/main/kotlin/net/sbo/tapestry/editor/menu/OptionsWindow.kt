package net.sbo.tapestry.editor.menu

import java.util.IdentityHashMap
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.menu.options.RowList
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref

/**
 * The state of the element menu: which element and tab it shows, where it is and what the mouse holds in it. [elementOptions] draws it.
 *
 * The window keeps its place at the left screen edge until the user drags the title. Every tab and every element starts at the same height
 * and only the lower end moves, so the controls stay below the mouse. Only a tab with a [RowList] has a fixed height, all others take the
 * height of their content and scroll when there is no room left below.
 *
 * A press on a row selects it and moving it saves the new order. Both go through [grab] so they never depend on a click reaching the
 * button.
 */
internal class OptionsWindow {
    var target: EditorTarget? = null
        private set

    private var left = 0
    private var top = 0
    private var width = 0
    private var height = 0
    private var moved = false
    private var grip: Element? = null
    private var offsetX = 0
    private var offsetY = 0

    var draggedSection: String? = null
        private set

    private var reordered = false
    var areasOf: String? = null
    var choosingAreas = false
    var section: String? = null
    var picker: String? = null
    var showPicker = false
    var notice: String? = null
    var deleting: String? = null

    var copying = false
        private set

    var copyTo = false
    var copyColors = false
    val copied = ArrayList<EditorTarget>()
    private val undone = ArrayList<EditorTarget>()
    private val matches = IdentityHashMap<EditorTarget, Boolean>()
    val dragging get() = grip != null || draggedSection != null
    private var fixed = false

    var part: String? = null
        private set

    val node = Ref<Element?>(null)
    private var placed = false
    val style get() = (if (placed) "" else "visibility: hidden; ") + if (fixed) "left: ${left}px; top: ${top}px; width: ${width}px; height: ${height}px;"
    else "left: ${left}px; top: ${top}px; width: ${width}px;"

    fun matches(screen: HudEditorScreen, item: EditorTarget): Boolean {
        val own = target ?: return false
        return matches.getOrPut(item) { screen.copyable(item, own) }
    }

    fun copying(screen: HudEditorScreen, on: Boolean) {
        if (copying == on) return
        copying = on
        copied.clear()
        undone.clear()
        matches.clear()
        fit(screen, resized = true)
    }

    /** A click on an element while picking. Reading from one element ends the picking, writing goes on for the next one. */
    fun pick(screen: HudEditorScreen, item: EditorTarget) {
        val own = target ?: return
        if (item === own || !matches(screen, item)) return
        if (copyTo) {
            if (item !in copied) copied += item
            undone.clear()
            screen.copyStyle(own, item, copyColors)
        } else {
            copying(screen, false)
            screen.copyStyle(item, own, copyColors)
        }
    }

    /** An undo or redo while picking also takes the mark of the last element or gives it back. */
    fun stepped(forward: Boolean) {
        if (forward) undone.removeLastOrNull()?.let { copied += it } else copied.removeLastOrNull()?.let { undone += it }
    }

    fun pickLabel(screen: HudEditorScreen, item: EditorTarget) = when {
        item === target -> item.label
        !matches(screen, item) -> "${item.label} has no matching style"
        item in copied -> "Applied to ${item.label}"
        copyTo -> "Apply to ${item.label}"
        else -> "Copy ${item.label}"
    }

    fun open(screen: HudEditorScreen, item: EditorTarget?) {
        grip = null
        draggedSection = null
        if (item == null || item.styleParts.none { it.key == part }) part = item?.styleParts?.firstOrNull()?.key
        if (item !== target) {
            section = null
            picker = null
            notice = null
            deleting = null
            areasOf = null
            copying = false
            copied.clear()
            matches.clear()
        }
        target = item
        if (item == null) return
        if (!moved) placed = false
        fit(screen)
    }

    fun choose(screen: HudEditorScreen, key: String) {
        part = key
        picker = null
        notice = null
        deleting = null
        fit(screen)
    }

    /** Sizes the window for the current target and tab. Once placed it only moves when it would leave the screen. */
    fun fit(screen: HudEditorScreen, resized: Boolean = false) {
        val item = target ?: return
        fixed = RowList.of(item) != null && part == Looks.SECTIONS && !copying
        width = minOf(if (item.styleParts.isNotEmpty()) 240 else 168, screen.width - 8)
        if (!moved) {
            left = EDGE
            top = ((screen.height - BOARD_HEIGHT) / 2).coerceAtLeast(4)
        }
        if (fixed) height = (screen.height - 4 - top).coerceIn(minOf(MIN_HEIGHT, screen.height - 8), minOf(BOARD_HEIGHT, screen.height - 8))
        else if (height == 0) height = 80
        if (fixed) placed = true
        if (fixed || resized) place(screen, left, top)
    }

    /**
     * The room for a list below [used] GUI pixels of other rows. It ends at the lower screen edge, but some rows always show. Then the window
     * moves up as far as it has to.
     */
    fun room(screen: HudEditorScreen, used: Int): Int {
        val most = screen.height - used
        return maxOf(most - (top - 4), minOf(MIN_LIST, most), 36)
    }

    /** Takes over the rendered height. Runs every frame while a menu is open. */
    fun settle(screen: HudEditorScreen) {
        if (target == null) return
        if (fixed && placed) return
        val element = node.current ?: return
        val measured = element.getBoundingClientRect().height.toInt()
        if (measured <= 0 || measured == height && placed) return
        if (!fixed) height = measured
        placed = true
        place(screen, left, top)
        element.inlineStyle = style
    }

    private fun place(screen: HudEditorScreen, x: Int, y: Int) {
        left = x.coerceIn(4, maxOf(4, screen.width - width - 4))
        top = y.coerceIn(4, maxOf(4, screen.height - height - 4))
    }

    fun contains(x: Int, y: Int) = target != null && x >= left && x < left + width && y >= top && y < top + height

    /** Takes hold of the title or of a row, or selects all rows. False leaves the press to the controls below the mouse. */
    fun grab(screen: HudEditorScreen, x: Double, y: Double): Boolean {
        val body = screen.root.document.body
        val px = x.toFloat()
        val py = y.toFloat()
        val title = body.querySelector("#options-grip")
        if (title != null && title.getBoundingClientRect().contains(px, py)) {
            grip = body.querySelector("#element-options") ?: return false
            offsetX = x.toInt() - left
            offsetY = y.toInt() - top
            return true
        }
        if (copying || part != Looks.SECTIONS || RowList.of(target) == null) return false
        val all = body.querySelector(".section-all")
        if (all != null && all.getBoundingClientRect().contains(px, py)) {
            screen.finishStyle()
            section = null
            return true
        }
        val list = body.querySelector(".menu-list") ?: return false
        if (!list.getBoundingClientRect().contains(px, py)) return false
        for (row in body.querySelectorAll(".section-row")) {
            if (!row.getBoundingClientRect().contains(px, py)) continue
            val eye = row.querySelector(".section-eye")
            if (eye != null && eye.getBoundingClientRect().contains(px, py)) return false
            val swatch = row.querySelector(".weaveui-color-input")
            if (swatch != null && swatch.getBoundingClientRect().contains(px, py)) return false
            draggedSection = row.id?.removePrefix("section-") ?: return false
            reordered = false
            return true
        }
        return false
    }

    fun drag(screen: HudEditorScreen, x: Double, y: Double): Boolean {
        if (draggedSection != null) {
            reorder(screen, y.toFloat())
            return true
        }
        val node = grip ?: return false
        val oldX = left
        val oldY = top
        place(screen, x.toInt() - offsetX, y.toInt() - offsetY)
        if (left != oldX || top != oldY) {
            placed = true
            moved = true
            node.inlineStyle = style
        }
        return true
    }

    /** Moves the dragged row. The target slot counts the other rows whose center lies above the pointer. */
    private fun reorder(screen: HudEditorScreen, y: Float) {
        val key = draggedSection ?: return
        val list = RowList.of(target) ?: return
        val rows = screen.root.document.body.querySelectorAll(".section-row")
        var slot = 0
        for (row in rows) {
            if (row.id == "section-$key") continue
            val rect = row.getBoundingClientRect()
            if (rect.y + rect.height / 2 < y) slot++
        }
        val keys = ArrayList(list.keys(screen.settings))
        val from = keys.indexOf(key)
        if (from < 0 || from == slot) return
        keys.add(slot.coerceIn(0, keys.size - 1), keys.removeAt(from))
        reordered = true
        screen.configure(list.reorder(screen.settings, keys))
    }

    /** Lets go of the window or the row. A row that never moved is selected. True when the caller has to draw the menu again. */
    fun release(): Boolean {
        val held = grip != null
        grip = null
        val key = draggedSection ?: return held
        if (!reordered) section = key
        draggedSection = null
        return true
    }

    private companion object {
        const val BOARD_HEIGHT = 360
        const val MIN_HEIGHT = 330
        const val MIN_LIST = 95
        const val EDGE = 6
    }
}
