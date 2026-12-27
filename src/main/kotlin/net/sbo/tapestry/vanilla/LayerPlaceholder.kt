package net.sbo.tapestry.vanilla

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.element.KeyedDocument
import net.sbo.weaveui.core.dsl.div

/** The labeled box the editor shows for a vanilla layer that has nothing to draw right now. */
internal class LayerPlaceholder(private val label: String) {
    private val document = KeyedDocument()

    fun draw(ctx: GuiGraphicsExtractor, x: Float, y: Float, w: Int, h: Int, scale: Float) =
        document.get(w to h) { div(className = "inactive-preview", style = "width: ${w}px; height: ${h}px;") { +label } }.draw(ctx, x, y, scale)

    fun release() = document.release()
}
