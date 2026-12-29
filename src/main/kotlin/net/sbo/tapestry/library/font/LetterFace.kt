package net.sbo.tapestry.library.font

import com.mojang.blaze3d.platform.NativeImage
import java.nio.ByteBuffer
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import net.minecraft.client.gui.font.providers.FreeTypeUtil
import org.lwjgl.system.MemoryStack
import org.lwjgl.system.MemoryUtil
import org.lwjgl.util.freetype.FT_Face
import org.lwjgl.util.freetype.FT_Matrix
import org.lwjgl.util.freetype.FreeType

/** One font file opened with FreeType. Its sizes count in text pixels, [SIZE] of them are the height of a line. */
internal class LetterFace private constructor(val data: ByteBuffer, val face: FT_Face) {
    fun has(codepoint: Int) = index(codepoint) != 0

    private fun index(codepoint: Int) = FreeType.FT_Get_Char_Index(face, codepoint.toLong())

    /** The width of a letter, on whole screen pixels at this [scale] like the one Minecraft reads for a plain letter. */
    fun advance(codepoint: Int, scale: Int): Float {
        val pixels = (SIZE * scale).roundToInt()
        FreeType.FT_Set_Pixel_Sizes(face, pixels, pixels)
        FreeTypeUtil.assertError(FreeType.FT_Load_Glyph(face, index(codepoint), FreeType.FT_LOAD_NO_BITMAP), "Measuring glyph")
        return requireNotNull(face.glyph()).advance().x() / FRACTION / scale
    }

    /**
     * Draws a letter for [scale] screen pixels per text pixel. Bitmaps inside of the font have no smooth edges and other sizes, so they are left out.
     * @param bold Makes the outline thicker, for a font without a bold file.
     * @param italic Slants the outline. Minecraft would slant the finished picture, which gives steps.
     * @return Null for a letter without a picture.
     */
    fun draw(codepoint: Int, scale: Float, bold: Boolean, italic: Boolean): GlyphPicture? {
        FreeTypeUtil.assertError(FreeType.FT_Set_Char_Size(face, 0L, (SIZE * scale * FRACTION).roundToLong(), 0, 0), "Sizing font")
        FreeTypeUtil.assertError(FreeType.FT_Load_Glyph(face, index(codepoint), FreeType.FT_LOAD_NO_BITMAP or LIGHT), "Loading glyph")
        val glyph = requireNotNull(face.glyph())
        if (bold) FreeType.FT_Outline_EmboldenXY(glyph.outline(), (SIZE * scale / BOLD * FRACTION).roundToLong(), 0L)
        if (italic) MemoryStack.stackPush().use { stack ->
            FreeType.FT_Outline_Transform(glyph.outline(), FT_Matrix.malloc(stack).xx(ONE).xy(SLANT).yx(0L).yy(ONE))
        }
        FreeTypeUtil.assertError(FreeType.FT_Render_Glyph(glyph, FreeType.FT_RENDER_MODE_NORMAL), "Drawing glyph")
        val bitmap = glyph.bitmap()
        val width = bitmap.width()
        val height = bitmap.rows()
        if (width == 0 || height == 0) return null
        check(bitmap.pixel_mode().toInt() == FreeType.FT_PIXEL_MODE_GRAY && bitmap.pitch() == width) { "The glyph is not grayscale" }
        val border = GlyphPicture.BORDER
        val image = NativeImage(width + border * 2, height + border * 2, false)
        SmoothGlyph.copyCoverage(requireNotNull(bitmap.buffer(width * height)), width, image.pixelBytes, border)
        return GlyphPicture(image, glyph.bitmap_left(), glyph.bitmap_top(), scale)
    }

    fun close() {
        synchronized(FreeTypeUtil.LIBRARY_LOCK) { FreeTypeUtil.checkError(FreeType.FT_Done_Face(face), "Deleting face") }
        MemoryUtil.memFree(data)
    }

    companion object {
        const val SIZE = 9f

        /** One part in this many of the letter height, about what a bold file adds. */
        private const val BOLD = 24f

        /** FreeType counts in parts of a pixel. */
        private const val FRACTION = 64f
        private const val ONE = 0x10000L

        /** 12 degrees like most italic files. */
        private const val SLANT = 0x366AL

        /** Moves the edges only up and down to whole pixels, so the letters keep their shape and their distance. */
        private const val LIGHT = FreeType.FT_RENDER_MODE_LIGHT and 15 shl 16

        fun open(bytes: ByteArray): LetterFace = synchronized(FreeTypeUtil.LIBRARY_LOCK) {
            require(bytes.isNotEmpty())
            val data = MemoryUtil.memAlloc(bytes.size)
            var face: FT_Face? = null
            try {
                data.put(bytes).flip()
                val loaded = MemoryStack.stackPush().use { stack ->
                    val pointer = stack.mallocPointer(1)
                    FreeTypeUtil.assertError(FreeType.FT_New_Memory_Face(FreeTypeUtil.getLibrary(), data, 0L, pointer), "Opening font")
                    FT_Face.create(pointer.get())
                }
                face = loaded
                val format = FreeType.FT_Get_Font_Format(loaded)
                require(format == "TrueType" || format == "CFF")
                FreeTypeUtil.assertError(FreeType.FT_Select_Charmap(loaded, FreeType.FT_ENCODING_UNICODE), "Reading Unicode characters")
                LetterFace(data, loaded)
            } catch (error: Throwable) {
                face?.let { FreeType.FT_Done_Face(it) }
                MemoryUtil.memFree(data)
                throw error
            }
        }
    }
}
