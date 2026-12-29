package net.sbo.tapestry.editor.input

import com.mojang.blaze3d.platform.InputConstants
import kotlin.math.abs
import net.minecraft.client.Minecraft
import net.minecraft.client.input.MouseButtonEvent
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.move.ElementDrag

/**
 * Decides whether the mouse belongs to an element, to the element menu or to the panel. A left press selects an element and may drag it,
 * a release without movement opens its menu and so does a right click. A press beside every element draws an area that selects several, with
 * Ctrl also a press on one.
 *
 * Every function returns null when WeaveUI should handle the event, else the result for Minecraft.
 */
internal class EditorMouse(private val screen: HudEditorScreen, private val panel: EditorPanel) {
    private var pressed: EditorTarget? = null

    /** What was selected below the mouse before the press. Another click on the same spot then goes on to the next element. */
    private var before: EditorTarget? = null
    private var pressX = 0.0
    private var pressY = 0.0
    private val hits get() = screen.hits
    private val drag get() = screen.drag

    private fun primary(click: MouseButtonEvent) = screen.isPrimary(click)

    /**
     * An open menu gets the click first, then the panel, then the elements. A click outside of an open menu closes it, except on the switches
     * for the grid and the like. A right click beside every element gives false. An open dropdown of the panel takes every click, so it can
     * close.
     */
    fun clicked(click: MouseButtonEvent): Boolean? {
        if (panel.binding != null && !primary(click)) return panel.bound(InputConstants.Type.MOUSE.getOrCreate(click.button()))
        if (panel.covered || panel.tour.covers(click.x.toInt(), click.y.toInt()) || hits.overPopover(click.x, click.y) || !panel.menuOpen && hits.dropdown) return null
        before = screen.selected?.takeIf { hits.under(it, click.x, click.y) }
        if (panel.menuOpen) {
            if (panel.menu.contains(click.x.toInt(), click.y.toInt()) || hits.overMenu(click.x, click.y)) {
                if (primary(click) && panel.menu.grab(screen, click.x, click.y)) {
                    panel.changed()
                    return true
                }
                return null
            }
            if (panel.menu.copying) {
                pressed = null
                if (primary(click)) hits.pickAt(click.x, click.y)?.let { panel.menu.pick(screen, it) } else panel.menu.copying(screen, false)
                panel.changed()
                panel.relabel()
                return true
            }
            if (hits.overSwitches(click.x, click.y)) return null
            val hit = if (Tapestry.enabled && !hits.overPanel(click.x, click.y)) hits.targetAt(click.x, click.y, true) else null
            if (hit == null) panel.options(null) else if (hit !== panel.menu.target && before == null) panel.options(hit)
        }
        if (Tapestry.enabled && click.button() == InputConstants.MOUSE_BUTTON_RIGHT && !hits.overPanel(click.x, click.y)) {
            val target = hits.targetAt(click.x, click.y, true) ?: return false
            panel.options(target, click.x.toInt(), click.y.toInt())
            return true
        }
        if (primary(click) && panel.grab(click.x, click.y)) {
            screen.root.document.focusedElement?.blur()
            return true
        }
        if (!primary(click) || hits.overPanel(click.x, click.y)) return null
        screen.root.document.focusedElement?.blur()
        pressed = if (Tapestry.enabled) hits.targetAt(click.x, click.y, true) else null
        pressX = click.x
        pressY = click.y
        val target = if (Minecraft.getInstance().hasControlDown()) null else hits.grabAt(click.x, click.y)
        screen.select(target ?: pressed)
        if (target == null) {
            screen.area.press(click.x, click.y)
            return true
        }
        panel.reveal(target)
        drag.grab(target, click.x, click.y)
        return true
    }

    fun dragged(click: MouseButtonEvent): Boolean? {
        if (panel.menu.drag(screen, click.x, click.y) || panel.drag(click.x, click.y)) return true
        if (screen.area.drag(click.x, click.y, screen.elements.previews, hits::movable)) return true
        val target = screen.selected
        if (!drag.draggingElement || target == null) return null
        if (!drag.moved && pressed != null && near(click)) return true
        drag.drag(target, click.x, click.y)
        return true
    }

    /**
     * A press without movement opens the menu of the element and selects it. On an element that was selected already it takes the next one below. The press may have selected the element below a locked one,
     * so the selection is checked even when the menu is open already.
     */
    fun released(click: MouseButtonEvent): Boolean? {
        if (primary(click) && panel.menu.drag(screen, click.x, click.y)) {
            if (panel.menu.release()) panel.changed()
            return true
        }
        if (primary(click) && panel.drag(click.x, click.y)) return panel.release()
        if (primary(click) && screen.area.release()) {
            pressed = null
            val found = screen.area.targets.toList()
            screen.select(found.singleOrNull())
            if (found.size > 1) screen.area.targets += found
            panel.changed()
            return true
        }
        val clicked = pressed?.takeIf { primary(click) && !drag.moved && near(click) }?.let { top ->
            before?.let { hits.below(it, click.x, click.y) } ?: top
        }
        if (primary(click)) pressed = null
        val dragged = drag.draggingElement && primary(click)
        if (dragged) drag.release(click.x, click.y)
        if (clicked != null) {
            screen.area.clear()
            if (clicked !== panel.menu.target) panel.options(clicked, click.x.toInt(), click.y.toInt())
            else if (clicked !== screen.selected) screen.select(clicked)
        }
        return if (dragged || clicked != null) true else null
    }

    private fun near(click: MouseButtonEvent) =
        abs(click.x - pressX) < CLICK_SLOP && abs(click.y - pressY) < CLICK_SLOP

    /** Scales the selected element. Over the panel and the menus the wheel scrolls their lists instead. */
    fun scrolled(mouseX: Double, mouseY: Double, vertical: Double): Boolean? {
        if (panel.menu.copying) return true
        val target = screen.selected
        if (panel.covered || panel.tour.covers(mouseX.toInt(), mouseY.toInt()) || hits.overPopover(mouseX, mouseY) || panel.menuOpen && hits.overMenu(mouseX, mouseY) ||
            panel.menu.contains(mouseX.toInt(), mouseY.toInt()) || target == null || target.locked || target.hidden || hits.overPanel(mouseX, mouseY)
        ) {
            return null
        }
        val minecraft = Minecraft.getInstance()
        drag.zoom(target, mouseX, mouseY, vertical.toFloat() * ElementDrag.step(minecraft.hasControlDown(), minecraft.hasShiftDown()))
        return true
    }

    private companion object {
        const val CLICK_SLOP = 3.0
    }
}
