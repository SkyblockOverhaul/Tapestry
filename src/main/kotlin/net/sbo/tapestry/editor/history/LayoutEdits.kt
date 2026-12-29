package net.sbo.tapestry.editor.history

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.move.detach
import net.sbo.tapestry.editor.move.members
import net.sbo.tapestry.element.HudOrder
import net.sbo.tapestry.element.HudPiece

/**
 * Changes the place, the visibility and the lock of elements and undoes every edit. Each action here is one undo step.
 * A gesture that takes longer, like a drag, opens its step with [beginEdit] and closes it with [finish].
 */
internal class LayoutEdits(private val screen: HudEditorScreen, private val panel: EditorPanel, private val history: EditHistory) {
    private val settings get() = screen.settings
    private val context get() = screen.context
    private val groups get() = screen.groups

    /** Opens an undo step for these elements. It ends an open style gesture first so both get their own step. */
    fun beginEdit(targets: List<EditorTarget>) {
        screen.finishStyle()
        history.begin(context, groups, targets, screen::isPinned)
    }

    /** Closes the open step. Steps with [nudge] right after each other, like from a held key, are one undo step. */
    fun finish(nudge: Boolean = false) {
        history.finish(groups, settings.styles, nudge = nudge)
        panel.changed()
    }

    /** Undoes or redoes the last step. The editor switches to the context the step was made in. */
    fun undo(forward: Boolean) {
        if (screen.draggingElement) screen.drag.endDrag()
        screen.finishStyle()
        val restored = history.apply(forward, { mode ->
            if (context != mode) screen.configure(settings.copy(context = mode))
            groups
        }, screen::isPinned, screen::notifyEdit, { settings.styles }, screen.styleEdits::statShow, { styles, show ->
            val next = settings.copy(styles = styles)
            screen.configure(if (show == null) next else next.copy(
                statFormats = if (show.format == null) next.statFormats - show.stat else next.statFormats + (show.stat to show.format),
                hiddenStatNames = if (show.nameless) next.hiddenStatNames + show.stat else next.hiddenStatNames - show.stat
            ))
        }) ?: return
        screen.drag.unblock()
        if (screen.selected?.hidden == true) screen.select(null)
        screen.updateGroups(restored)
        panel.changed()
    }

    fun detach(target: EditorTarget) {
        beginEdit(listOf(target))
        screen.updateGroups(groups.detach(target.editorId))
        finish()
    }

    fun hide(target: EditorTarget) {
        if (!target.hideable) return
        beginEdit(listOf(target))
        target.visibility(!target.hidden)
        finish()
        if (screen.selected === target) screen.select(null)
    }

    /** All of them at once, as one undo step. */
    fun hide(targets: List<EditorTarget>) {
        val wanted = targets.filter { it.hideable && !it.hidden }
        if (wanted.isEmpty()) return
        beginEdit(wanted)
        for (target in wanted) target.visibility(true)
        finish()
        screen.select(null)
    }

    fun lock(target: EditorTarget) {
        beginEdit(listOf(target))
        target.lock(!target.locked)
        finish()
        if (screen.selected === target) screen.select(null)
    }

    /** Several steps right after each other are one undo step. */
    fun layer(target: EditorTarget, value: Int) {
        val piece = target as? HudPiece ?: return
        beginEdit(listOf(target))
        piece.layerTo(value.coerceIn(HudOrder.RANGE))
        finish(nudge = true)
    }

    fun ownIn(target: EditorTarget, mode: HudContext) = mode != HudContext.GAME && mode.name in target.snapshot().overrides

    private fun withGroup(target: EditorTarget): List<EditorTarget> {
        val members = groups.members(target.editorId) ?: return listOf(target)
        return screen.elements.items.filter { it.editorId in members }.ifEmpty { listOf(target) }
    }

    fun followGame(targets: List<EditorTarget>) {
        val mode = context.name
        relayout(targets.filter { ownIn(it, context) }) { it.copy(overrides = it.overrides - mode) }
    }

    /** The placement of the current context becomes the one of every context. The members of the group do the same with their own. */
    fun useEverywhere(target: EditorTarget) {
        val mode = context
        relayout(withGroup(target)) { it.inContext(mode).copy(overrides = emptyMap(), layer = it.layer) }
    }

    private fun relayout(targets: List<EditorTarget>, change: (HudLayout) -> HudLayout) {
        if (targets.isEmpty()) return
        beginEdit(targets)
        for (target in targets) {
            screen.notifyEdit(target)
            target.restore(change(target.snapshot()))
        }
        finish()
    }

    /**
     * In Chat and Inventory the element and its group return to the Game placement. In Game the element alone goes back to its default and
     * leaves the group.
     */
    fun reset(target: EditorTarget) {
        if (context != HudContext.GAME) return followGame(withGroup(target))
        beginEdit(listOf(target))
        screen.updateGroups(groups.detach(target.editorId))
        screen.notifyEdit(target)
        target.reset()
        finish()
        screen.select(null)
    }
}
