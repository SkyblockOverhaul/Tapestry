package net.sbo.tapestry.element.effect

import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.gui.render.TextureSetup
import net.sbo.weaveui.fabric.render.GuiPipelineRef
import net.sbo.weaveui.fabric.render.GuiPipelines
import org.joml.Matrix3x2f

/** A border whose color runs from corner to corner. [colors] has them as ARGB: top left, bottom left, bottom right, top right. */
internal class CornerBorder(
    pose: Matrix3x2f, x: Float, y: Float, width: Float, height: Float, radius: Float, private val line: Float, private val colors: IntArray
) : FrameQuad(pose, x, y, width, height, radius) {
    override fun vertex(consumer: VertexConsumer, corner: Int, px: Float, py: Float) {
        consumer.addVertexWith2DPose(pose, px, py).setColor(colors[corner]).setUv(px - x - width / 2f, py - y - height / 2f)
            .setUv1(eighths(width / 2f), eighths(height / 2f)).radii().setLineWidth(-line)
    }

    override fun pipeline(): GuiPipelineRef = GuiPipelines.ROUNDED_RECT

    override fun textureSetup(): TextureSetup = TextureSetup.noTexture()
}
