package net.sbo.tapestry.library.font

import com.mojang.blaze3d.font.GlyphProvider
import com.mojang.blaze3d.font.UnbakedGlyph
import it.unimi.dsi.fastutil.ints.IntOpenHashSet
import it.unimi.dsi.fastutil.ints.IntSet
import net.sbo.tapestry.skyblock.ServerIcons

/**
 * The chosen font together with the icons of Hypixel. Only the default font gets them, because the fonts of mods can use the same characters
 * for something else.
 */
internal class IconProvider(private val font: GameGlyphs, private val pack: List<GlyphProvider.Conditional>) : GlyphProvider {
    override fun getGlyph(codepoint: Int): UnbakedGlyph? {
        val file = ServerIcons.file(codepoint) ?: return font.getGlyph(codepoint)
        val glyph = pack.firstNotNullOfOrNull { it.provider().getGlyph(codepoint) } ?: return null
        return IconGlyph(glyph, font, codepoint, file)
    }

    override fun getSupportedGlyphs(): IntSet = IntOpenHashSet(font.supportedGlyphs).apply { addAll(ServerIcons.codes) }
}
