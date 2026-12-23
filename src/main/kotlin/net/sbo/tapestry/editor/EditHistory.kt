package net.sbo.tapestry.editor

import net.sbo.tapestry.api.EditorTarget
import net.sbo.tapestry.api.ElementStyle
import net.sbo.tapestry.api.HudContext
import net.sbo.tapestry.api.HudLayout

internal typealias Groups = List<List<String>>
internal typealias Styles = Map<String, ElementStyle>

/** What one stat shows. Only copying a style between stats changes it together with the styles. Other stats never change with it. */
internal data class StatShow(val stat: String, val format: String?, val nameless: Boolean)

/**
 * One transaction per gesture. Only the affected layouts are kept. No snapshots during pointer movement.
 * A style gesture keeps the whole style map of its start. The maps are immutable, so this costs one reference.
 */
internal class EditHistory {
    private data class Entry(val target: EditorTarget, val layout: HudLayout, val pinned: Boolean)
    private data class Frame(val context: HudContext, val groups: Groups, val entries: List<Entry>, val styles: Styles? = null, val show: StatShow? = null)

    private val undo = ArrayDeque<Frame>()
    private val redo = ArrayDeque<Frame>()
    private var pending: Frame? = null
    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()

    fun begin(context: HudContext, groups: Groups, targets: List<EditorTarget>, pinned: (EditorTarget) -> Boolean) {
        if (pending == null) pending = Frame(context, groups, targets.map { Entry(it, it.snapshot(), pinned(it)) })
    }

    fun beginStyle(context: HudContext, groups: Groups, styles: Styles, show: StatShow? = null) {
        if (pending == null) pending = Frame(context, groups, emptyList(), styles, show)
    }

    fun finish(groups: Groups, styles: Styles, show: StatShow? = null) {
        val frame = pending ?: return
        pending = null
        val sameStyles = (frame.styles == null || frame.styles == styles) && (frame.show == null || frame.show == show)
        if (sameStyles && groups == frame.groups && frame.entries.all { it.layout == it.target.snapshot() }) return
        redo.clear()
        if (undo.size == 100) undo.removeFirst()
        undo.addLast(frame)
    }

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
        undo.clear()
        redo.clear()
    }
}
