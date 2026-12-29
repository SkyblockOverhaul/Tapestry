package net.sbo.tapestry.library.font

import com.mojang.blaze3d.font.GlyphInfo
import net.minecraft.client.gui.font.TextRenderable
import net.minecraft.client.gui.font.glyphs.BakedGlyph
import net.minecraft.network.chat.Style

/**
 * One letter in every size and look that is in use. Bold and italic are pictures of their own, because Minecraft would draw the plain one
 * twice, stretch it and slant it.
 * @param draw Draws the letter in a look for a scale. The look is a sum of [BOLD] and [ITALIC].
 */
internal class ScaledGlyph(
    private val info: GlyphInfo, private val font: GameGlyphs, private val codepoint: Int, private val draw: (look: Int, scale: Float) -> GlyphPicture?
) : BakedGlyph {
    private val sizes = arrayOfNulls<BakedGlyph>(SLOTS * LOOKS)

    override fun info() = info

    fun forget(slot: Int) {
        for (look in 0 until LOOKS) sizes[look * SLOTS + slot] = null
    }

    override fun createGlyph(
        x: Float, y: Float, color: Int, shadowColor: Int, style: Style, boldOffset: Float, shadowOffset: Float
    ): TextRenderable.Styled? {
        val aim = font.aim
        val left = aim.x(x)
        val top = aim.y(y)
        val look = (if (style.isBold) BOLD else 0) + if (style.isItalic) ITALIC else 0
        val upright = font.upright(style)

        fun at(slot: Int): TextRenderable.Styled? {
            val place = look * SLOTS + slot
            val glyph = sizes[place] ?: font.bake(info, codepoint, slot) { draw(look, it) }.also { sizes[place] = it }
            return glyph.createGlyph(left, top, color, shadowColor, upright, 0f, SmoothGlyph.strokeOffset(font.scale(slot)))
        }

        if (aim.slot != GlyphAim.WORLD) return at(aim.slot)
        return at(GlyphAim.WORLD)?.let { near -> WorldGlyph(near, style) { at(GlyphAim.WORLD + it) } }
    }

    companion object {
        const val BOLD = 1
        const val ITALIC = 2
        private const val LOOKS = 4
        private const val SLOTS = GlyphAim.WORLD + WorldGlyph.LEVELS
    }
}
