package net.sbo.tapestry.editor.canvas

import kotlin.math.abs
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.move.SnapAxis
import net.sbo.tapestry.vanilla.ScreenCenter

internal class EditorGrid(private val screen: HudEditorScreen) {
    /**
     * The two center lines mark the exact middle, where the camera aims. The grid counts from there.
     * The grid shows while it is turned on and during a drag with Shift, which snaps to it.
     */
    fun draw(ctx: GuiGraphicsExtractor) {
        if (screen.settings.grid || screen.drag.snapsToGridOnly) {
            grid(ctx, ScreenCenter.x, screen.width, true)
            grid(ctx, ScreenCenter.y, screen.height, false)
        }
        PixelLines.line(ctx, ScreenCenter.x, true, EditorColors.CENTER_LINE)
        PixelLines.line(ctx, ScreenCenter.y, false, EditorColors.CENTER_LINE)
    }

    private fun grid(ctx: GuiGraphicsExtractor, middle: Float, size: Int, upright: Boolean) {
        var at = middle % SnapAxis.GRID
        while (at < size) {
            if (abs(at - middle) > 1f) PixelLines.line(ctx, at, upright, EditorColors.GRID_LINE)
            at += SnapAxis.GRID
        }
    }
}
