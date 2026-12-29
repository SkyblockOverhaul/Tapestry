package net.sbo.tapestry.editor.input

import kotlin.math.roundToInt
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.vanilla.VanillaLayer

/** Finds what lies under the pointer: an element of the HUD or one of the editor windows. Positions are in GUI pixels. */
internal class PointerHits(private val screen: HudEditorScreen, private val panel: EditorPanel) {
    private val selected get() = screen.selected
    private val previews get() = screen.elements.previews
    private val root get() = screen.root

    /** The element to highlight in this frame. There is none during a drag and over the editor windows. */
    fun hovered(mouseX: Int, mouseY: Int): EditorTarget? {
        return when {
            screen.draggingElement || screen.area.drawing || panel.covers(mouseX, mouseY) -> null
            panel.menu.copying -> pickAt(mouseX.toDouble(), mouseY.toDouble())
            else -> targetAt(mouseX.toDouble(), mouseY.toDouble(), true)
        }
    }

    /**
     * The topmost element at a point. An inactive or screen filling element that is selected wins over the ones above it, so it can be
     * dragged. Other screen filling elements are never hit. Without [includeLocked] a press reaches what lies below locked elements.
     */
    fun targetAt(x: Double, y: Double, includeLocked: Boolean): EditorTarget? {
        val focus = selected
        if (focus != null && !focus.hidden && !focus.locked && screen.active(focus) &&
            (screen.inactive(focus) || focus is VanillaLayer && focus.fullScreen) && hit(focus, x, y)
        ) return focus
        for (i in previews.indices.reversed()) {
            val item = previews[i]
            if (!includeLocked && item.locked || item is VanillaLayer && item.fullScreen) continue
            if (screen.active(item) && hit(item, x, y)) return item
        }
        return null
    }

    /** Whether an element that can be moved lies at a point, no matter what covers it. */
    fun under(target: EditorTarget, x: Double, y: Double) =
        target in previews && !target.hidden && screen.active(target) && !(target is VanillaLayer && target.fullScreen) && hit(target, x, y)

    fun movable(target: EditorTarget) = !target.locked && !target.hidden && !screen.inactive(target) && screen.active(target) &&
        !(target is VanillaLayer && target.fullScreen)

    /** The next element below [target] at a point, or the topmost one when there is none. */
    fun below(target: EditorTarget, x: Double, y: Double): EditorTarget? {
        for (i in previews.indexOf(target) - 1 downTo 0) if (under(previews[i], x, y)) return previews[i]
        for (i in previews.indices.reversed()) if (under(previews[i], x, y)) return previews[i]
        return null
    }

    /**
     * What a press grabs. An element of the drawn area comes first, so all of them can be moved. Then the selected element wins over a larger one that covers it, so it can be dragged out from below. A smaller one on
     * top of it still wins.
     */
    fun grabAt(x: Double, y: Double): EditorTarget? {
        screen.area.targets.lastOrNull { under(it, x, y) }?.let { return it }
        val top = targetAt(x, y, false)
        val held = selected ?: return top
        if (top == null || held.locked || !under(held, x, y)) return top
        return if (held.drawnWidth * held.drawnHeight <= top.drawnWidth * top.drawnHeight) held else top
    }

    /**
     * The element Copy style picks at a point. The smallest matching one wins, so an element on a frame stays reachable. Without a match
     * it is the topmost element, which only names itself.
     */
    fun pickAt(x: Double, y: Double): EditorTarget? {
        var best: EditorTarget? = null
        for (i in previews.indices.reversed()) {
            val item = previews[i]
            if (item === selected || item is VanillaLayer && item.fullScreen || !screen.active(item) || !hit(item, x, y)) continue
            if (!panel.menu.matches(screen, item)) continue
            if (best == null || item.drawnWidth * item.drawnHeight < best.drawnWidth * best.drawnHeight) best = item
        }
        return best ?: targetAt(x, y, true)
    }

    private fun hit(target: EditorTarget, x: Double, y: Double) =
        x >= target.renderX.roundToInt() && x < (target.renderX + target.drawnWidth).roundToInt() &&
            y >= target.renderY.roundToInt() && y < (target.renderY + target.drawnHeight).roundToInt()

    fun overPanel(x: Double, y: Double) = !panel.menu.copying &&
        over("#panel", x, y)

    /** The row at the bottom of the panel with grid, snap, link and blur. */
    fun overSwitches(x: Double, y: Double) = over("#panel-switches", x, y)

    /** Content that overflows the menu box still belongs to the menu. */
    fun overMenu(x: Double, y: Double): Boolean {
        val window = panel.menu.node.current ?: return false
        return window.contains(root.painter.hitTest(x.toFloat(), y.toFloat()))
    }

    val dropdown get() = root.document.body.querySelector(".weaveui-select-menu") != null

    /** An open color picker or dropdown belongs to the menu even when WeaveUI places it outside of the menu box. */
    fun overPopover(x: Double, y: Double) = over(".weaveui-color-popover", x, y) || over(".weaveui-select-menu", x, y)

    private fun over(selector: String, x: Double, y: Double) =
        root.document.body.querySelector(selector)?.getBoundingClientRect()?.contains(x.toFloat(), y.toFloat()) == true
}
