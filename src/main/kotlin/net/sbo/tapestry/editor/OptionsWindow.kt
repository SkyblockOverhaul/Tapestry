package net.sbo.tapestry.editor

import net.sbo.tapestry.api.EditorTarget
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.skyblock.Looks
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref
import java.util.IdentityHashMap

/**
 * The window opens at the left screen edge, centered vertically. It follows its own height there until the title is dragged.
 * After a drag it stays where the user put it for the rest of the editor session. A window resize pulls it back into view.
 * Scoreboard sections and tab list widgets reorder by dragging, see [RowList]. Each crossing of a row center saves the new order once.
 * A press on a row that never moves selects that section for styling. A press on All sections selects all at once.
 * Both selections go through [grab] so they never depend on a click reaching the button.
 * Elements with style parts get one tab per part and open on the first one. Such menus are wider.
 * Only a tab with such rows has a fixed height. Other tabs take their content height, measured once per frame while open.
 */
internal class OptionsWindow {
    var target: EditorTarget? = null
        private set
    private var left = 0
    private var top = 0
    private var width = 0
    private var height = 0

    /** True once the user dragged the window. It then keeps its place for every element. */
    private var moved = false
    private var grip: Element? = null
    private var offsetX = 0
    private var offsetY = 0
    var draggedSection: String? = null
        private set
    private var reordered = false

    /** The row styled in the Sections or Widgets tab. Null is all of them at once. */
    var section: String? = null

    /** The image row with an open picker as `part/property`. Null while no picker is open. */
    var picker: String? = null

    /** A short message under the open picker, for example files an import refused. */
    var notice: String? = null

    /** The texture whose delete button was clicked once. A second click deletes it. */
    var deleting: String? = null

    /** True while the user picks an element on the HUD for Copy style. The window shrinks to a small bar and the panel hides. */
    var copying = false
        private set

    /** The picker writes onto the clicked elements instead of reading from one. */
    var copyTo = false

    /** Also copy the text and bar colors that differ per element. */
    var copyColors = false

    /** Elements that already took the style since picking started, in click order. */
    val copied = ArrayList<EditorTarget>()

    /** Whether an element shares a style with [target]. Asked every frame while picking, so each answer is kept. */
    private val matches = IdentityHashMap<EditorTarget, Boolean>()

    fun matches(screen: HudEditorScreen, item: EditorTarget): Boolean {
        val own = target ?: return false
        return matches.getOrPut(item) { screen.copyable(item, own) }
    }

    fun copying(screen: HudEditorScreen, on: Boolean) {
        if (copying == on) return
        copying = on
        copied.clear()
        matches.clear()
        fit(screen, resized = true)
    }

    /** Reading from one element ends the picking. Writing goes on for the next one. */
    fun pick(screen: HudEditorScreen, item: EditorTarget) {
        val own = target ?: return
        if (item === own || !matches(screen, item)) return
        if (copyTo) {
            if (item !in copied) copied += item
            screen.copyStyle(own, item, copyColors)
        } else {
            copying(screen, false)
            screen.copyStyle(item, own, copyColors)
        }
    }

    /** The label next to the pointer while picking. */
    fun pickLabel(screen: HudEditorScreen, item: EditorTarget) = when {
        item === target -> item.label
        !matches(screen, item) -> "${item.label} has no matching style"
        item in copied -> "Applied to ${item.label}"
        copyTo -> "Apply to ${item.label}"
        else -> "Copy ${item.label}"
    }

    val dragging get() = grip != null || draggedSection != null
    private var fixed = false
    /** The open style tab. Null for an element without style parts. */
    var part: String? = null
        private set
    val node = Ref<Element?>(null)
    /** False until the first measured height placed the window. It stays hidden until then. */
    private var placed = false
    val style get() = (if (placed) "" else "visibility: hidden; ") + if (fixed) "left: ${left}px; top: ${top}px; width: ${width}px; height: ${height}px;"
    else "left: ${left}px; top: ${top}px; width: ${width}px;"

    fun open(screen: HudEditorScreen, item: EditorTarget?) {
        grip = null
        draggedSection = null
        if (item == null || item.styleParts.none { it.key == part }) part = item?.styleParts?.firstOrNull()?.key
        if (item !== target) {
            section = null
            picker = null
            notice = null
            deleting = null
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

    /**
     * Size the window for the current target and tab. Once placed the window never moves on its own.
     * Only a [resized] screen pulls it back inside the viewport.
     */
    fun fit(screen: HudEditorScreen, resized: Boolean = false) {
        val item = target ?: return
        fixed = RowList.of(item) != null && part == Looks.SECTIONS && !copying
        width = minOf(if (item.styleParts.isNotEmpty()) 240 else 168, screen.width - 8)
        if (fixed) height = minOf(BOARD_HEIGHT, screen.height - 8)
        else if (height == 0) height = 80
        if (fixed && (!placed || !moved)) {
            dock(screen)
            placed = true
        } else if (resized) place(screen, left, top)
    }

    /** Adopt the rendered height. Until the user moved the window it stays centered at the left edge. */
    fun settle(screen: HudEditorScreen) {
        if (target == null) return
        if (fixed && placed) return
        val element = node.current ?: return
        val measured = element.getBoundingClientRect().height.toInt()
        if (measured <= 0 || measured == height && placed) return
        if (!fixed) height = measured
        if (!placed || !moved) {
            dock(screen)
            placed = true
        } else place(screen, left, top)
        element.inlineStyle = style
    }

    /** The default place: [EDGE] pixels from the left screen edge and centered vertically. */
    private fun dock(screen: HudEditorScreen) = place(screen, EDGE, (screen.height - height) / 2)

    private fun clampX(screen: HudEditorScreen, x: Int) = x.coerceIn(4, maxOf(4, screen.width - width - 4))

    private fun clampY(screen: HudEditorScreen, y: Int) = y.coerceIn(4, maxOf(4, screen.height - height - 4))

    private fun place(screen: HudEditorScreen, x: Int, y: Int) {
        left = clampX(screen, x)
        top = clampY(screen, y)
    }

    fun contains(x: Int, y: Int) = target != null && x >= left && x < left + width && y >= top && y < top + height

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

    /** The target slot counts the other rows whose center lies above the pointer. */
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

    /** Returns true when a row drag ended so the caller can redraw without the drag state. A row that never moved is selected. */
    fun release(): Boolean {
        grip = null
        val key = draggedSection ?: return false
        if (!reordered) section = key
        draggedSection = null
        return true
    }

    private companion object {
        /** Fixed height of a tab with a row list. The list scrolls inside it. */
        const val BOARD_HEIGHT = 360

        /** Gap between the docked window and the left screen edge. */
        const val EDGE = 6
    }
}
