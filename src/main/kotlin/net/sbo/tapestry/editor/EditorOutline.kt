package net.sbo.tapestry.editor

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.EditorTarget
import net.sbo.weaveui.core.css.ComputedStyle
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.paint.PaintCommand
import net.sbo.weaveui.fabric.render.CommandRenderer

/** Draw the editor ring outside the original border in the same local coordinates as WeaveUIHud. */
internal class EditorOutline {
    private var style: ComputedStyle? = null
    private var width = 0f
    private var height = 0f
    private var color = 0
    private var fill = 0
    private var commands: List<PaintCommand> = emptyList()

    fun draw(ctx: GuiGraphicsExtractor, target: EditorTarget, element: Element, stroke: Int, background: Int) {
        val box = element.box
        if (style !== element.style || width != box.width || height != box.height || color != stroke || fill != background) {
            rebuild(element, stroke, background)
        }
        val pose = ctx.pose()
        pose.pushMatrix()
        try {
            pose.translate(target.renderX, target.renderY)
            pose.scale(target.scale, target.scale)
            pose.translate(box.x, box.y)
            CommandRenderer.draw(ctx, commands)
        } finally {
            pose.popMatrix()
        }
    }

    private fun rebuild(element: Element, stroke: Int, background: Int) {
        val css = element.style
        style = css
        width = element.box.width
        height = element.box.height
        color = stroke
        fill = background
        val base = minOf(width, height)
        val radii = floatArrayOf(
            css.borderTopLeftRadius.resolve(base) ?: 0f,
            css.borderTopRightRadius.resolve(base) ?: 0f,
            css.borderBottomRightRadius.resolve(base) ?: 0f,
            css.borderBottomLeftRadius.resolve(base) ?: 0f
        )
        for (i in radii.indices) if (radii[i] > 0f) radii[i] += 1f
        commands = listOf(PaintCommand.Box(-1f, -1f, width + 2f, height + 2f, fill, radii, FloatArray(4) { 1f }, IntArray(4) { color }))
    }
}
