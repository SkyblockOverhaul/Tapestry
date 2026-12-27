package net.sbo.tapestry.element

import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.fabric.WeaveUIHud

/** One document that is made on its first use and built again only when its key changes. */
internal class KeyedDocument {
    private var document: WeaveUIHud? = null
    private var key: Any? = null

    /** @param next Stands for everything [content] depends on. */
    fun get(next: Any, content: NodeBuilder.() -> Unit): WeaveUIHud {
        val current = document ?: WeaveUIHud(Looks.STYLES).also { document = it }
        if (key != next) {
            key = next
            current.render(content)
        }
        return current
    }

    fun release() {
        document?.unmount()
        document = null
        key = null
    }
}
