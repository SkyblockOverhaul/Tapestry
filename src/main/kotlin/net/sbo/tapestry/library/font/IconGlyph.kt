package net.sbo.tapestry.library.font

import com.mojang.blaze3d.font.UnbakedGlyph
import net.minecraft.client.gui.font.TextRenderable
import net.minecraft.client.gui.font.glyphs.BakedGlyph
import net.minecraft.network.chat.Style
import net.sbo.tapestry.vanilla.VanillaHud

/** Only SkyBlock means these icons with its characters. Everywhere else the glyph of the resource pack stays. */
internal class IconGlyph(private val pack: UnbakedGlyph, private val font: GameGlyphs, private val codepoint: Int, private val file: String) : UnbakedGlyph {
    override fun info() = pack.info()

    override fun bake(stitcher: UnbakedGlyph.Stitcher): BakedGlyph {
        val original = pack.bake(stitcher)
        val icon = font.icon(info(), codepoint, file)
        return object : BakedGlyph {
            override fun info() = original.info()

            override fun createGlyph(
                x: Float, y: Float, color: Int, shadowColor: Int, style: Style, boldOffset: Float, shadowOffset: Float
            ): TextRenderable.Styled? {
                val glyph = if (VanillaHud.inSkyBlock()) icon else original
                return glyph.createGlyph(x, y, color, shadowColor, style, boldOffset, shadowOffset)
            }
        }
    }
}
