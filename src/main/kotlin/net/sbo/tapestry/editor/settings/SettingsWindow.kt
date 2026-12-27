package net.sbo.tapestry.editor.settings

import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.modal
import net.sbo.weaveui.core.dsl.scroll

/** The frame all windows of the editor share. [size] is a CSS class for another size. */
internal fun NodeBuilder.settingsWindow(title: String, close: () -> Unit, size: String = "editor-preferences", content: NodeBuilder.() -> Unit) {
    modal(open = true, onClose = close, className = "editor-help $size") {
        div(className = "help-header") {
            div(className = "help-title") { +title }
            button(className = "help-close", title = "Close (Esc)", onClick = { close() }) { +"Close" }
        }
        scroll(className = "help-body weaveui-autohide") { content() }
    }
}
