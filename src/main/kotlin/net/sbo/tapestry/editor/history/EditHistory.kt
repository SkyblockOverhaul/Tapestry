package net.sbo.tapestry.editor.history

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.editor.move.Groups
import net.sbo.tapestry.time.GameClock

internal typealias Styles = Map<String, ElementStyle>

/**
 * The undo and redo steps of an open editor, one per gesture. [begin] or [beginStyle] opens a step and [finish] closes it. A step
 * remembers the state before the change, so an undo restores it and puts the current state on the other stack.
 *
 * Only the affected layouts are kept. The style maps are immutable, so a style step costs one reference.
 */
internal class EditHistory {
    private data class Entry(val target: EditorTarget, val layout: HudLayout, val pinned: Boolean)

    /** One step. [styles] is null for a step that only moved elements, [show] is null unless it changed what a stat shows. */
    private data class Frame(val context: HudContext, val groups: Groups, val entries: List<Entry>, val styles: Styles? = null, val show: StatShow? = null)

    private val undo = ArrayDeque<Frame>()
    private val redo = ArrayDeque<Frame>()
    private var pending: Frame? = null

    /** The step of a held key, its following steps join it. */
    private var nudged: Frame? = null
    private var nudgedAt = 0L
    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()

    /**
     * Opens a step for changes of the layout. Does nothing while a step is open, so the first state of a gesture counts. [pinned] tells
     * whether the host marked an element as edited.
     */
    fun begin(context: HudContext, groups: Groups, targets: List<EditorTarget>, pinned: (EditorTarget) -> Boolean) {
        if (pending == null) pending = Frame(context, groups, targets.map { Entry(it, it.snapshot(), pinned(it)) })
    }

    /** Opens a step for changes of the look. [show] is what a stat shows before the change, or null when that does not change. */
    fun beginStyle(context: HudContext, groups: Groups, styles: Styles, show: StatShow? = null) {
        if (pending == null) pending = Frame(context, groups, emptyList(), styles, show)
    }

    /**
     * Closes the open step and keeps it when something changed. With [nudge] it joins the last one when both come from the same held key
     * within [NUDGE_MS].
     */
    fun finish(groups: Groups, styles: Styles, show: StatShow? = null, nudge: Boolean = false) {
        val frame = pending ?: return
        pending = null
        val sameStyles = (frame.styles == null || frame.styles == styles) && (frame.show == null || frame.show == show)
        if (sameStyles && groups == frame.groups && frame.entries.all { it.layout == it.target.snapshot() }) return
        redo.clear()
        val now = GameClock.now()
        val last = undo.lastOrNull()
        val joined = nudge && last != null && last === nudged && now - nudgedAt < NUDGE_MS && last.context == frame.context &&
            last.groups == frame.groups && last.entries.map { it.target } == frame.entries.map { it.target }
        nudgedAt = now
        if (joined) return
        nudged = if (nudge) frame else null
        if (undo.size == 100) undo.removeFirst()
        undo.addLast(frame)
    }

    /**
     * Restores the last step and stores the current state for the way back. Returns the groups of the step, or null when there is nothing
     * to undo or redo.
     *
     * @param forward True to redo, false to undo.
     * @param switch Changes the editor to the context of the step and returns its current groups.
     * @param pin Hands the mark of the restored state back to the host.
     * @param restyle Puts the styles of the step back, and what a stat showed unless that is null.
     */
    fun apply(
        forward: Boolean,
        switch: (HudContext) -> Groups,
        pinned: (EditorTarget) -> Boolean,
        pin: (EditorTarget, Boolean) -> Unit,
        styles: () -> Styles,
        show: (String) -> StatShow,
        restyle: (Styles, StatShow?) -> Unit
    ): Groups? {
        val from = if (forward) redo else undo
        val to = if (forward) undo else redo
        val frame = from.removeLastOrNull() ?: return null
        val groups = switch(frame.context)
        val current = frame.entries.map { Entry(it.target, it.target.snapshot(), pinned(it.target)) }
        to.addLast(Frame(frame.context, groups, current, frame.styles?.let { styles() }, frame.show?.let { show(it.stat) }))
        frame.styles?.let { restyle(it, frame.show) }
        for (entry in frame.entries) {
            entry.target.restore(entry.layout)
            pin(entry.target, entry.pinned)
        }
        return frame.groups
    }

    fun clear() {
        pending = null
        nudged = null
        undo.clear()
        redo.clear()
    }

    private companion object {
        const val NUDGE_MS = 600L
    }
}
