package net.sbo.tapestry.library.font

import com.mojang.blaze3d.font.GlyphBitmap
import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.systems.RenderSystem
//#if MC > 26.2
//$$ import com.mojang.renderpearl.api.textures.GpuTexture
//#else
import com.mojang.blaze3d.textures.GpuTexture
//#endif

/** The picture has an empty border of one pixel, so smoothing never reaches the next glyph of the atlas. */
internal class GlyphPicture(private val image: NativeImage, private val left: Int, private val top: Int, private val scale: Float) : GlyphBitmap, AutoCloseable {
    var prepare: (GpuTexture) -> Unit = {}

    override fun getPixelWidth() = image.width
    override fun getPixelHeight() = image.height
    override fun getOversample() = scale
    override fun getBearingLeft() = (left - BORDER) / scale
    override fun getBearingTop() = (top + BORDER) / scale
    override fun isColored() = true

    override fun upload(x: Int, y: Int, texture: GpuTexture) {
        prepare(texture)
        write(image, x, y, texture)
    }

    override fun close() = image.close()

    companion object {
        const val BORDER = 1

        /** A new texture can hold anything, and smoothing reads a bit of what lies between the glyphs. */
        fun clear(texture: GpuTexture) = NativeImage(texture.getWidth(0), texture.getHeight(0), true).use { write(it, 0, 0, texture) }

        private fun write(image: NativeImage, x: Int, y: Int, texture: GpuTexture) {
            val encoder = RenderSystem.getDevice().createCommandEncoder()
            //#if MC >= 26.4
            //$$ image.writeToGpuTexture(encoder, texture, 0, 0, x, y)
            //#else
            encoder.writeToTexture(texture, image, 0, 0, x, y)
            //#endif
        }
    }
}
