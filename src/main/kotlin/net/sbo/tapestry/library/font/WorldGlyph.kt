package net.sbo.tapestry.library.font

import com.mojang.blaze3d.vertex.VertexConsumer
import kotlin.math.sqrt
import kotlin.math.tan
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.font.TextRenderable
import net.minecraft.network.chat.Style
import org.joml.Matrix4fc

/**
 * A letter in the world. Its size on the screen is only known when it draws, so it takes the fitting picture then. All of them are in the same
 * atlas, so [near] answers everything else.
 */
internal class WorldGlyph(private val near: TextRenderable.Styled, private val style: Style, private val at: (Int) -> TextRenderable?) : TextRenderable.Styled by near {
    override fun style() = style

    override fun render(pose: Matrix4fc, buffer: VertexConsumer, packedLightCoords: Int, flat: Boolean) {
        val level = level(pixels(pose))
        val glyph = if (level == 0) near else at(level) ?: near
        glyph.render(pose, buffer, packedLightCoords, flat)
    }

    companion object {
        const val LEVELS = 4

        /** The first picture has 8 pixels per text pixel and each next one half of it. None gets smaller than half its size. */
        fun scale(level: Int) = 8f / (1 shl level)

        fun level(pixels: Float) = if (pixels > scale(1)) 0 else if (pixels > scale(2)) 1 else if (pixels > scale(3)) 2 else 3

        private var fov = 0f
        private var height = 0
        private var factor = 0f

        /** Screen pixels of something as large as its distance. */
        fun factor(height: Int, fov: Float) = height / (2 * tan(Math.toRadians(fov / 2.0)).toFloat())

        /** A spyglass and zoom mods change only the field of view of the camera and not the option. */
        private fun factor(): Float {
            val mc = Minecraft.getInstance()
            val nextFov = mc.gameRenderer.mainCamera().fov
            val nextHeight = mc.window.height
            if (nextFov != fov || nextHeight != height) {
                fov = nextFov
                height = nextHeight
                factor = factor(height, fov)
            }
            return factor
        }

        /** Screen pixels per text pixel. The pose counts from the camera. */
        private fun pixels(pose: Matrix4fc): Float {
            val size = sqrt(pose.m10() * pose.m10() + pose.m11() * pose.m11() + pose.m12() * pose.m12())
            val distance = sqrt(pose.m30() * pose.m30() + pose.m31() * pose.m31() + pose.m32() * pose.m32())
            return size * factor() / distance.coerceAtLeast(0.01f)
        }
    }
}
