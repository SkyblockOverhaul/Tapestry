package net.sbo.tapestry.editor.canvas

import kotlin.math.roundToInt
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.editor.HudEditorScreen

/** Draws what a dragged element snapped to: a line over the whole screen for an aligned edge and markers for two equal gaps. */
internal class SnapGuides(private val screen: HudEditorScreen) {
    fun draw(ctx: GuiGraphicsExtractor) {
        val target = screen.selected
        val drag = screen.drag
        if (drag.draggingElement && drag.moved && target != null) {
            val horizontal = drag.horizontal
            val vertical = drag.vertical
            if (horizontal.aligned(target.renderX, target.drawnWidth)) PixelLines.line(ctx, horizontal.guide, true, EditorColors.GUIDE)
            if (vertical.aligned(target.renderY, target.drawnHeight)) PixelLines.line(ctx, vertical.guide, false, EditorColors.GUIDE)
            if (horizontal.spaced) {
                val y = (target.renderY + target.drawnHeight * 0.5f).roundToInt()
                gap(ctx, horizontal.gapStart, horizontal.gapEnd, y, true)
                gap(ctx, horizontal.nextStart, horizontal.nextEnd, y, true)
            }
            if (vertical.spaced) {
                val x = (target.renderX + target.drawnWidth * 0.5f).roundToInt()
                gap(ctx, vertical.gapStart, vertical.gapEnd, x, false)
                gap(ctx, vertical.nextStart, vertical.nextEnd, x, false)
            }
        }
    }

    private fun gap(ctx: GuiGraphicsExtractor, from: Float, to: Float, at: Int, horizontal: Boolean) {
        val a = from.roundToInt()
        val b = to.roundToInt()
        if (b <= a) return
        if (horizontal) {
            ctx.fill(a, at, b, at + 1, EditorColors.SPACING)
            ctx.fill(a, at - 2, a + 1, at + 3, EditorColors.SPACING)
            ctx.fill(b - 1, at - 2, b, at + 3, EditorColors.SPACING)
        } else {
            ctx.fill(at, a, at + 1, b, EditorColors.SPACING)
            ctx.fill(at - 2, a, at + 3, a + 1, EditorColors.SPACING)
            ctx.fill(at - 2, b - 1, at + 3, b, EditorColors.SPACING)
        }
    }
}
