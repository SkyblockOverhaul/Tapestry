package net.sbo.tapestry.library.font

import com.mojang.blaze3d.font.GlyphInfo
import net.minecraft.client.gui.font.TextRenderable
import net.minecraft.client.gui.font.glyphs.BakedGlyph
import net.minecraft.network.chat.Style

/** Stands in for a letter that cannot be drawn. */
internal class BlankGlyph(private val info: GlyphInfo) : BakedGlyph {
    override fun info() = info

    override fun createGlyph(
        x: Float, y: Float, color: Int, shadowColor: Int, style: Style, boldOffset: Float, shadowOffset: Float
    ): TextRenderable.Styled? = null
}
