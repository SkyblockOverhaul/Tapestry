package net.sbo.tapestry.editor.move

import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.vanilla.ScreenCenter
import net.sbo.tapestry.vanilla.VanillaLayer

/**
 * Moves and scales the selected element together with its group. A press starts with [grab], every frame follows the mouse with
 * [updateDrag] and [endDrag] makes one undo step of it. On its way the element snaps to the screen, to other elements and to the grid.
 * Alt pulls one element out of its group and turns snapping off. Shift only uses the grid and the lines of the screen.
 */
internal class ElementDrag(private val screen: HudEditorScreen, private val panel: EditorPanel) {
    val horizontal = SnapAxis()
    val vertical = SnapAxis()
    private val movement = GroupMove()
    private val candidates = ArrayList<EditorTarget>()

    var draggingElement = false
        private set

    var moved = false
        private set

    var blocked = false
        private set

    var contact: EditorTarget? = null
        private set

    private var separating = false
    private var grabX = 0.0
    private var grabY = 0.0
    private var lastMouseX = 0.0
    private var lastMouseY = 0.0
    private var lastFree = false
    private var lastGridOnly = false
    val snapsToGridOnly get() = draggingElement && lastGridOnly
    private val minecraft get() = Minecraft.getInstance()
    private val settings get() = screen.settings
    private val groups get() = screen.groups
    private val selected get() = screen.selected
    private val previews get() = screen.elements.previews
    private val items get() = screen.elements.items
    private val width get() = screen.width
    private val height get() = screen.height

    /** Several selected elements stay together whatever the keys say, and never link to others. */
    private val several get() = screen.area.targets.size > 1

    /** Starts a drag at the mouse position in GUI pixels. When the group of the element cannot move it only sets [blocked]. */
    fun grab(target: EditorTarget, mouseX: Double, mouseY: Double) {
        separating = minecraft.hasAltDown() && !several
        if (!prepareMove(target, separating)) return
        draggingElement = true
        grabX = mouseX - target.renderX
        grabY = mouseY - target.renderY
        candidates.clear()
        val unit = 1f / minecraft.window.guiScale.toFloat()
        horizontal.begin(width, previews.size, unit, ScreenCenter.x)
        vertical.begin(height, previews.size, unit, ScreenCenter.y)
        for (i in previews.indices) {
            val other = previews[i]
            if (other in movement.targets || !screen.active(other) || screen.inactive(other) || other is VanillaLayer && other.fullScreen) continue
            candidates.add(other)
            horizontal.add(other.renderX, other.drawnWidth)
            vertical.add(other.renderY, other.drawnHeight)
        }
    }

    /** Collects what moves along and opens an undo step. With [free] the group stays behind. Returns false when the group is blocked. */
    private fun prepareMove(target: EditorTarget, free: Boolean): Boolean {
        val members = when {
            free -> null
            several -> screen.area.targets.flatMap { groups.members(it.editorId) ?: listOf(it.editorId) }.distinct()
            else -> groups.members(target.editorId)
        }
        blocked = !movement.begin(target, members, items, width, height) || !movement.targets.all(screen::active)
        if (blocked) {
            panel.changed()
            return false
        }
        screen.edits.beginEdit(movement.targets)
        return true
    }

    /**
     * Moves a running drag to the current mouse position. Runs every frame before the element draws, so it does not lag behind the
     * mouse. While the input stays the same it only compares a few numbers.
     */
    fun updateDrag() {
        val target = selected ?: return
        if (!draggingElement || !moved) return
        val mouse = minecraft.mouseHandler
        drag(target, mouse.getScaledXPos(minecraft.window), mouse.getScaledYPos(minecraft.window))
    }

    fun drag(target: EditorTarget, mouseX: Double, mouseY: Double) {
        val free = separating || minecraft.hasAltDown()
        if (!moved && free && !separating && !several) {
            separating = true
            movement.begin(target, null, items, width, height)
        }
        val gridOnly = !free && minecraft.hasShiftDown()
        if (moved && lastMouseX == mouseX && lastMouseY == mouseY && lastFree == free && lastGridOnly == gridOnly) return
        lastGridOnly = gridOnly
        lastMouseX = mouseX
        lastMouseY = mouseY
        lastFree = free
        val snap = settings.snap && !free && !gridOnly
        val grid = gridOnly || settings.grid && !free
        val rawX = (mouseX - grabX).toFloat()
        val rawY = (mouseY - grabY).toFloat()
        val x = horizontal.resolve(rawX, target.drawnWidth, rawY, target.drawnHeight, vertical, snap || gridOnly, grid, gridOnly)
        val y = vertical.resolve(rawY, target.drawnHeight, x, target.drawnWidth, horizontal, snap || gridOnly, grid, gridOnly)
        if (!moved) for (i in movement.targets.indices) screen.notifyEdit(movement.targets[i])
        moved = true
        movement.move(ScreenCenter.snap(x), ScreenCenter.snap(y))
        contact = if (Tapestry.enabled && snap && settings.link && !separating && !several) movement.contact(candidates, horizontal, vertical) else null
    }

    /**
     * Moves an element and its group without snapping, for the arrow keys and the zoom. Outside of a drag the undo step stays open, so the
     * caller has to finish it.
     */
    fun move(target: EditorTarget, x: Float, y: Float) {
        if (!draggingElement && !prepareMove(target, false)) return
        for (i in movement.targets.indices) screen.notifyEdit(movement.targets[i])
        movement.move(x, y)
        if (draggingElement) moved = true else movement.commit()
    }

    fun release(mouseX: Double, mouseY: Double) {
        if (moved) selected?.let { drag(it, mouseX, mouseY) }
        endDrag()
    }

    fun endDrag() {
        val target = selected
        if (moved && target != null) {
            movement.commit()
            val other = contact
            if (separating) screen.updateGroups(groups.detach(target.editorId))
            else if (other != null) screen.updateGroups(groups.join(target.editorId, other.editorId))
        }
        screen.edits.finish()
        contact = null
        draggingElement = false
        moved = false
    }

    fun forget() {
        blocked = false
        draggingElement = false
        moved = false
    }

    /** Clears the hint of a blocked group, because an undo may have changed the groups. */
    fun unblock() {
        blocked = false
    }

    fun clear() = candidates.clear()

    /** Changes the scale as one undo step, for the buttons of the menu. A [delta] of 0.1 adds 10%. */
    fun adjustScale(target: EditorTarget, delta: Float) {
        if (target.locked || target.hidden) return
        resize(target, delta)
        screen.edits.finish()
    }

    /**
     * Changes the scale and keeps it between 50% and 500%. During a drag the mouse keeps holding the same point of the element. Outside of
     * a drag the undo step stays open, so the caller has to finish it.
     */
    fun resize(target: EditorTarget, delta: Float) {
        val old = target.scale
        val next = (old + delta).coerceIn(0.5f, 5f)
        if (old == next) return
        if (draggingElement && moved) movement.commit()
        if (!draggingElement) screen.edits.beginEdit(listOf(target))
        val factor = next / old
        target.scaleTo(next)
        if (draggingElement) {
            contact = null
            grabX *= factor
            grabY *= factor
            movement.limit(width, height)
        }
    }

    /** Changes the scale for the mouse wheel. The point under the mouse stays in place, unless the element has a group. */
    fun zoom(target: EditorTarget, mouseX: Double, mouseY: Double, delta: Float) {
        val before = target.scale
        val x = target.renderX
        val y = target.renderY
        val inside = mouseX >= x && mouseX < x + target.drawnWidth && mouseY >= y && mouseY < y + target.drawnHeight
        resize(target, delta)
        if (inside && before != target.scale && !screen.grouped(target)) {
            val factor = target.scale / before
            move(target, (mouseX - (mouseX - x) * factor).toFloat(), (mouseY - (mouseY - y) * factor).toFloat())
        }
        if (!draggingElement) screen.edits.finish()
    }

    companion object {
        /** How much one key press or one notch of the wheel changes the scale, 0.1 is 10%. */
        fun step(ctrl: Boolean, shift: Boolean): Float = when {
            ctrl && shift -> 0.05f
            ctrl -> 0.5f
            shift -> 0.01f
            else -> 0.1f
        }
    }
}
