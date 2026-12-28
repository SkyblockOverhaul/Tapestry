package net.sbo.tapestry.editor.settings

import net.minecraft.client.KeyMapping
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.keys.HudKeys
import net.sbo.weaveui.core.dsl.NodeBuilder

/** Shows the key of a keybind. A click waits for the next key or mouse button. */
internal fun NodeBuilder.keyChoice(panel: EditorPanel, mapping: KeyMapping) {
    val waiting = panel.binding === mapping
    chip(if (waiting) "Press a key" else HudKeys.label(mapping), waiting, "Click, then press a key. Esc removes it", style = "key-choice") {
        panel.bind(if (waiting) null else mapping)
    }
}
