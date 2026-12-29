package net.sbo.tapestry.element.effect

import com.mojang.blaze3d.vertex.VertexConsumer
import kotlin.math.roundToInt
import net.minecraft.client.gui.render.TextureSetup
import net.sbo.weaveui.fabric.render.GuiPipelineRef
import org.joml.Matrix3x2f
import org.joml.Vector2f

/** Shows the part of the blurred world that lies behind a frame. [color] tints it, the glass shader reads from it what to draw. [screenWidth] and [screenHeight] are the exact size of the screen in GUI pixels. */
internal class BlurPane(
    pose: Matrix3x2f, x: Float, y: Float, width: Float, height: Float, radius: Float,
    private val texture: TextureSetup, private val screenWidth: Float, private val screenHeight: Float,
    private val color: Int, private val shader: GuiPipelineRef
) : FrameQuad(pose, x, y, width, height, radius) {
    private val size = halves(width) + halves(height) * SHIFT

    private fun halves(length: Float) = (length * 2f).roundToInt().coerceIn(0, SHIFT - 1)

    /** The picture of the world has its first row at the bottom. */
    override fun vertex(consumer: VertexConsumer, corner: Int, px: Float, py: Float) {
        val place = pose.transformPosition(px, py, Vector2f())
        consumer.addVertexWith2DPose(pose, px, py).setColor(color).setUv(place.x / screenWidth, 1f - place.y / screenHeight)
            .setUv1(eighths(px - x - width / 2f), eighths(py - y - height / 2f)).radii().setLineWidth(size.toFloat())
    }

    override fun pipeline() = shader

    override fun textureSetup() = texture

    private companion object {
        const val SHIFT = 4096
    }
}
