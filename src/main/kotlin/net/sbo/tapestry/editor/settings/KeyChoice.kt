package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.keys.HudKey
import net.sbo.tapestry.keys.HudKeys
import net.sbo.weaveui.core.dsl.NodeBuilder

/** Null for an element that is not on the HUD. Its shortcut stays saved but does nothing. */
internal fun keyTitle(panel: EditorPanel, key: HudKey): String? =
    if (key.element) panel.rows.firstOrNull { it.editorId == key.id }?.label else key.title

internal fun conflictText(panel: EditorPanel, key: HudKey): String? {
    val others = HudKeys.conflicts(key) { keyTitle(panel, it) }
    return if (others.isEmpty()) null else "Also used by " + others.joinToString(", ")
}

/** The full list of other uses stays available on hover even in the narrow element menu. */
internal fun NodeBuilder.keyChoice(panel: EditorPanel, mapping: HudKey, conflict: String? = conflictText(panel, mapping)) {
    val waiting = panel.binding === mapping
    val style = if (conflict == null || waiting) "key-choice" else "key-choice conflict"
    val hint = if (waiting) "Press a key or mouse button. Esc clears it." else conflict ?: "Click, then press a key. Esc clears it."
    chip(if (waiting) "Press a key" else HudKeys.label(mapping), waiting, hint, style = style) {
        panel.bind(if (waiting) null else mapping)
    }
}
