package net.sbo.tapestry.element.effect

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.util.ARGB
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.mixin.hud.GuiGraphicsAccessor
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.style.Rainbow
import net.sbo.weaveui.fabric.WeaveUIHud
import net.sbo.weaveui.fabric.render.GuiPipelineRef
import net.sbo.weaveui.fabric.render.GuiPipelines
import org.joml.Matrix3x2f

/** What a frame can show besides its document: the blurred world or glass below it, the shine of the glass and a border with one color per corner. The values are read only after a change. */
internal class FrameEffects(private val look: ElementLook, private val part: String = Looks.FRAME) {
    private var seen = -1
    private var step = 0L
    private var blur = false
    private var glass = false
    private var radius = 0
    private var line = 0
    private var colors: IntArray? = null

    /** True while a corner runs through all colors. It needs no new document. */
    private var moving = false

    private fun read() {
        val moved = moving && Rainbow.step() != step
        if (seen == look.revision && !moved) return
        seen = look.revision
        step = Rainbow.step()
        val behind = look.shown(part, StyleProp.BLUR)
        blur = behind == "true"
        glass = behind == StyleProp.GLASS
        radius = look.shown(part, StyleProp.RADIUS)?.toIntOrNull()?.coerceIn(0, StyleProp.RADIUS.max) ?: 0
        line = look.length(part, StyleProp.BORDER_WIDTH) ?: 0
        colors = if (line > 0 && look.shown(part, StyleProp.BORDER_SIDES) == StyleProp.CORNERS) IntArray(ElementLook.corners.size) { i ->
            look.shown(part, ElementLook.corners[i])?.let(StyleProp::argb) ?: 0
        } else null
        moving = colors != null && ElementLook.corners.any { Rainbow.isRainbow(look.shown(part, it)) }
    }

    /** @param alpha For an element that fades, 1 shows it in full. */
    inline fun around(ctx: GuiGraphicsExtractor, x: Float, y: Float, width: Float, height: Float, scale: Float, alpha: Float = 1f, draw: () -> Unit) {
        below(ctx, x, y, width, height, scale, alpha)
        draw()
        above(ctx, x, y, width, height, scale, alpha)
    }

    /** Drawing can change the size of the [document], so what lies above it takes the new one. */
    inline fun around(ctx: GuiGraphicsExtractor, x: Float, y: Float, document: WeaveUIHud, scale: Float, alpha: Float = 1f, draw: () -> Unit) {
        below(ctx, x, y, document.width, document.height, scale, alpha)
        draw()
        above(ctx, x, y, document.width, document.height, scale, alpha)
    }

    fun below(ctx: GuiGraphicsExtractor, x: Float, y: Float, width: Float, height: Float, scale: Float, alpha: Float) {
        read()
        if (blur) pane(ctx, x, y, width, height, scale, WorldBlur.soft, GuiPipelines.ROUNDED_IMAGE, ARGB.white(alpha))
        else if (glass) pane(ctx, x, y, width, height, scale, WorldBlur.glass, GlassPipeline.GLASS, ARGB.white(alpha))
    }

    private fun pane(
        ctx: GuiGraphicsExtractor, x: Float, y: Float, width: Float, height: Float, scale: Float, world: WorldCopy, shader: GuiPipelineRef, color: Int
    ) {
        val w = FrameFit.side(width)
        val h = FrameFit.side(height)
        if (w <= 0f || h <= 0f) return
        val texture = world.texture() ?: return
        val window = Minecraft.getInstance().window
        val gui = window.guiScale.toFloat()
        val radius = FrameFit.radius(radius, w, h)
        add(ctx, BlurPane(pose(ctx, x, y, scale), 0f, 0f, w, h, radius, texture, window.width / gui, window.height / gui, color, shader))
    }

    /** Runs right after the document. The shine lies on its background, but it is too faint to cover text. */
    fun above(ctx: GuiGraphicsExtractor, x: Float, y: Float, width: Float, height: Float, scale: Float, alpha: Float) {
        if (glass) pane(ctx, x, y, width, height, scale, WorldBlur.glass, GlassPipeline.GLASS, ARGB.black(alpha))
        val colors = colors ?: return
        val w = FrameFit.side(width)
        val h = FrameFit.side(height)
        if (w > 0f && h > 0f) add(ctx, CornerBorder(pose(ctx, x, y, scale), 0f, 0f, w, h, FrameFit.radius(radius, w, h), line.toFloat(), colors))
    }

    private fun pose(ctx: GuiGraphicsExtractor, x: Float, y: Float, scale: Float) = Matrix3x2f(ctx.pose()).translate(x, y).scale(scale, scale)

    private fun add(ctx: GuiGraphicsExtractor, quad: FrameQuad) = (ctx as GuiGraphicsAccessor).`tapestry$state`().addGuiElement(quad)
}
