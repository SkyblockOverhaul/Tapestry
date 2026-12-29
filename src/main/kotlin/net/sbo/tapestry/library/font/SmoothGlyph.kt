package net.sbo.tapestry.library.font

import com.mojang.blaze3d.font.GlyphBitmap
import com.mojang.blaze3d.font.GlyphInfo
import com.mojang.blaze3d.font.UnbakedGlyph
import java.nio.ByteBuffer
import java.nio.ByteOrder
import net.minecraft.client.gui.font.glyphs.BakedGlyph

/** A letter of the chosen font. A full Minecraft pixel is too far for the shadow of a thin font, so its offset is a whole number of screen pixels. */
internal class SmoothGlyph(
    private val source: UnbakedGlyph,
    private val font: GameGlyphs,
    private val codepoint: Int
) : UnbakedGlyph, GlyphInfo {
    private val boldAdvance by lazy(LazyThreadSafetyMode.NONE) { font.boldAdvance(codepoint, getAdvance()) }

    override fun info(): GlyphInfo = this
    override fun getAdvance() = source.info().advance
    override fun getAdvance(bold: Boolean) = if (bold) boldAdvance else getAdvance()
    override fun getBoldOffset() = boldAdvance - getAdvance()
    override fun getShadowOffset() = font.strokeOffset

    /** A space has no picture and never asks the stitcher, but its own width when bold. */
    override fun bake(stitcher: UnbakedGlyph.Stitcher): BakedGlyph {
        val baked = source.bake(object : UnbakedGlyph.Stitcher by stitcher {
            override fun stitch(info: GlyphInfo, bitmap: GlyphBitmap) = font.scaled(this@SmoothGlyph, codepoint)
        })
        return if (baked is ScaledGlyph) baked else BlankGlyph(this)
    }

    companion object {
        /** Color times coverage would give dark edges, so the coverage is only in the alpha. [rgba] is larger by a [border] on each side. */
        fun copyCoverage(mask: ByteBuffer, width: Int, rgba: ByteBuffer, border: Int) {
            rgba.order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until rgba.limit() / 4) rgba.putInt(i * 4, 0xFFFFFF)
            val row = width + border * 2
            for (i in 0 until mask.limit()) {
                rgba.putInt(((i / width + border) * row + i % width + border) * 4, mask[i].toInt() shl 24 or 0xFFFFFF)
            }
        }

        fun strokeOffset(scale: Float) = (scale / 2).toInt().coerceAtLeast(1) / scale
    }
}
