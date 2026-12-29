package net.sbo.tapestry.element.free

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.fabric.WeaveUIHud

/**
 * Lines that move many times per second, each in its own small document. The large document around them only keeps their place, so it
 * stays cached while a name waves. Per frame call [begin], then [draw] for every line and [end].
 *
 * A document cuts off what lies outside of it, like the top of tall letters. So its content has [ROOM] pixels of padding on every side in
 * skyblock.css, and [draw] takes them off again.
 */
internal class LiveTexts {
    private class Entry(val document: WeaveUIHud) {
        var text: Any? = null
        var look: Any? = null
    }

    private val entries = ArrayList<Entry>()
    private var used = 0

    fun begin() {
        used = 0
    }

    /**
     * Draws one line.
     *
     * @param layer The scale the pose already has.
     * @param text Stands for the content. The line is built again only when this is another object.
     * @param look Stands for the style. The line is also built again when this changed.
     */
    fun draw(ctx: GuiGraphicsExtractor, x: Float, y: Float, size: Float, layer: Float, text: Any, look: Any, content: NodeBuilder.() -> Unit) {
        if (used == entries.size) entries += Entry(WeaveUIHud(Looks.STYLES))
        val entry = entries[used++]
        if (entry.text !== text || entry.look != look) {
            entry.text = text
            entry.look = look
            entry.document.render(content)
        }
        val pose = ctx.pose()
        pose.pushMatrix()
        pose.translate(x - ROOM * size, y - ROOM * size)
        pose.scale(1f / layer, 1f / layer)
        entry.document.draw(ctx, 0f, 0f, size * layer)
        pose.popMatrix()
    }

    fun end() {
        while (entries.size > used) entries.removeLast().document.unmount()
    }

    fun release() {
        begin()
        end()
    }

    private companion object {
        /** Padding of `.tab-live` and `.chat-live` in skyblock.css. */
        const val ROOM = 4
    }
}
