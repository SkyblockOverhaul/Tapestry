package net.sbo.tapestry.editor.screens

import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.modal

/** The small window that shows in place of the editor while Tapestry is not running. */
internal fun NodeBuilder.promptWindow(title: String, close: () -> Unit, content: NodeBuilder.() -> Unit) =
    modal(open = true, onClose = close, className = "editor-help enable-prompt") {
        div(className = "help-header") {
            div(className = "help-title") { +title }
        }
        content()
    }
