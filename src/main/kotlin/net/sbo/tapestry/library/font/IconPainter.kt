package net.sbo.tapestry.library.font

import com.github.weisj.jsvg.SVGDocument
import com.github.weisj.jsvg.parser.LoaderContext
import com.github.weisj.jsvg.parser.SVGLoader
import com.github.weisj.jsvg.view.ViewBox
import com.mojang.blaze3d.platform.NativeImage
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import kotlin.math.roundToInt

/** Draws the own SVG icons as letters of the Minecraft font, in place of the 7 pixel glyphs of Hypixel. */
internal object IconPainter {
    /** The drawings leave a small edge free, so the picture is larger than the glyph it replaces. */
    private const val SIZE = 8.5f
    private const val MIDDLE = 3.5f
    private const val WHITE = 0xFFFFFF
    private val documents = HashMap<String, SVGDocument>()

    fun draw(file: String, advance: Float, scale: Float): GlyphPicture {
        val size = (SIZE * scale).roundToInt().coerceAtLeast(1)
        val picture = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val graphics = picture.createGraphics()
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            documents.getOrPut(file) { load(file) }.render(null, graphics, ViewBox(0f, 0f, size.toFloat(), size.toFloat()))
        } finally {
            graphics.dispose()
        }
        val border = GlyphPicture.BORDER
        val image = NativeImage(size + border * 2, size + border * 2, false)
        for (y in 0 until image.height) for (x in 0 until image.width) {
            val inside = x - border in 0 until size && y - border in 0 until size
            image.setPixel(x, y, if (inside) picture.getRGB(x - border, y - border) or WHITE else WHITE)
        }
        val left = ((advance - 1f - SIZE) / 2 * scale).roundToInt()
        val top = ((GlyphAim.BASELINE - MIDDLE + SIZE / 2) * scale).roundToInt()
        return GlyphPicture(image, left, top, scale)
    }

    private fun load(file: String): SVGDocument {
        val path = "/assets/" + file.replace(':', '/')
        return requireNotNull(javaClass.getResourceAsStream(path)) { path }.use { SVGLoader().load(it, null, LoaderContext.createDefault()) }
            ?: error("$path is no SVG")
    }
}
