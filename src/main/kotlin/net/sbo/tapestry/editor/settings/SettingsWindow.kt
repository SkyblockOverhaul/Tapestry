package net.sbo.tapestry.editor.settings

import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.modal
import net.sbo.weaveui.core.dsl.scroll

/**
 * The frame all windows of the editor share.
 * @param size CSS classes for another size.
 * @param page Another one starts at the top again.
 * @param top Stays in place while the content scrolls.
 */
internal fun NodeBuilder.settingsWindow(
    title: String, close: () -> Unit, size: String = "editor-preferences", page: Any? = null, top: NodeBuilder.() -> Unit = {}, content: NodeBuilder.() -> Unit
) {
    modal(open = true, onClose = close, className = "editor-help $size") {
        div(className = "help-header") {
            div(className = "help-title") { +title }
            button(className = "help-close", title = "Close (Esc)", onClick = { close() }) { +"Close" }
        }
        top()
        scroll(className = "help-body weaveui-autohide", key = "$title/$page") { content() }
    }
}
