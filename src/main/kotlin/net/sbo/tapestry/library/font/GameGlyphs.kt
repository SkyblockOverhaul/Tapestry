package net.sbo.tapestry.library.font

import com.mojang.blaze3d.font.GlyphInfo
import com.mojang.blaze3d.font.TrueTypeGlyphProvider
import com.mojang.blaze3d.font.UnbakedGlyph
import com.mojang.blaze3d.platform.NativeImage
//#if MC > 26.2
//$$ import com.mojang.renderpearl.api.textures.GpuTexture
//#else
import com.mojang.blaze3d.textures.GpuTexture
//#endif
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.font.GlyphStitcher
import net.minecraft.client.gui.font.glyphs.BakedGlyph
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph
import net.minecraft.client.gui.font.glyphs.EffectGlyph
import net.minecraft.network.chat.Style
import net.minecraft.resources.Identifier
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.mixin.hud.SheetGlyphAccessor
import org.lwjgl.util.freetype.FreeType

/**
 * Uses the same glyph atlas and metrics for measuring and drawing as the Minecraft font.
 * @param heavy The bold file of the font. Without one bold letters get thicker outlines.
 */
internal class GameGlyphs(private val plain: LetterFace, private val heavy: LetterFace?, val scale: Int) :
    TrueTypeGlyphProvider(plain.data, plain.face, LetterFace.SIZE, scale.toFloat(), 0f, 0f, "") {

    val strokeOffset = SmoothGlyph.strokeOffset(scale.toFloat())
    val scales = GlyphScales(scale.toFloat(), ::forget)
    val aim = GlyphAim()
    private val glyphs = HashMap<Int, ScaledGlyph>()
    private val icons = HashMap<Int, ScaledGlyph>()
    private val gui = atlas("gui")
    private val world = atlas("world")
    private val blank = HashSet<GpuTexture>()

    /** A plain white area in the atlas of the world. Its middle keeps the edges sharp despite the smoothing. */
    val box: EffectGlyph? by lazy(LazyThreadSafetyMode.NONE) {
        val image = NativeImage(BOX, BOX, false)
        for (y in 0 until BOX) for (x in 0 until BOX) image.setPixel(x, y, -1)
        val glyph = GlyphPicture(image, 0, 0, 1f).use { stitch(GlyphInfo.simple(0f), it, GlyphAim.WORLD) }
        glyph?.also {
            val sheet = it as SheetGlyphAccessor
            val u = (sheet.`tapestry$u0`() + sheet.`tapestry$u1`()) / 2
            val v = (sheet.`tapestry$v0`() + sheet.`tapestry$v1`()) / 2
            sheet.`tapestry$u0`(u)
            sheet.`tapestry$u1`(u)
            sheet.`tapestry$v0`(v)
            sheet.`tapestry$v1`(v)
        }
    }
    private var closed = false
    private var reported = false

    override fun getGlyph(codepoint: Int): UnbakedGlyph? {
        if (!text(codepoint)) return null
        val glyph = super.getGlyph(codepoint) ?: return null
        return SmoothGlyph(glyph, this, codepoint)
    }

    /** All font sets share the letters, so a resource reload draws none of them again. */
    fun scaled(info: GlyphInfo, codepoint: Int) = glyphs.getOrPut(codepoint) { ScaledGlyph(info, this, codepoint) { look, scale -> draw(codepoint, look, scale) } }

    fun icon(info: GlyphInfo, codepoint: Int, file: String) =
        icons.getOrPut(codepoint) { ScaledGlyph(info, this, codepoint) { _, scale -> IconPainter.draw(file, info.advance, scale) } }

    /** A bold letter is as wide as its picture, so bold text keeps even gaps. */
    fun boldAdvance(codepoint: Int, advance: Float): Float = synchronized(plain.face) {
        if (closed || heavy == null || !heavy.has(codepoint)) advance + strokeOffset else heavy.advance(codepoint, scale)
    }

    /** Icons are centered in the width the resource pack gives them, so another pack needs new ones. */
    fun forgetIcons() = icons.clear()

    private fun forget(slot: Int) {
        for (glyph in glyphs.values) glyph.forget(slot)
        for (icon in icons.values) icon.forget(slot)
    }

    fun scale(slot: Int) = if (slot >= GlyphAim.WORLD) WorldGlyph.scale(slot - GlyphAim.WORLD) else scales[slot]

    /** Runs in the middle of a frame. A letter that fails stays blank and must never stop the game. */
    fun bake(info: GlyphInfo, codepoint: Int, slot: Int, draw: (Float) -> GlyphPicture?): BakedGlyph {
        try {
            var scale = scale(slot)
            while (true) {
                val picture = draw(scale) ?: break
                if (picture.pixelWidth <= ATLAS && picture.pixelHeight <= ATLAS) picture.use { return stitch(info, it, slot) ?: BlankGlyph(info) }
                picture.close()
                scale /= 2
            }
        } catch (error: RuntimeException) {
            report(codepoint, error)
        }
        return BlankGlyph(info)
    }

    private var styled = Style.EMPTY
    private var upright = Style.EMPTY

    /** The style without bold and italic, because the picture already has both. All letters of a text share one. */
    fun upright(style: Style): Style {
        if (styled !== style) {
            styled = style
            upright = style.withBold(false).withItalic(false)
        }
        return upright
    }

    private fun stitch(info: GlyphInfo, picture: GlyphPicture, slot: Int): BakedSheetGlyph? {
        if (slot < GlyphAim.WORLD) return gui.stitch(info, picture)
        smoothAtlas = true
        picture.prepare = { if (blank.add(it)) GlyphPicture.clear(it) }
        try {
            return world.stitch(info, picture)
        } finally {
            smoothAtlas = false
        }
    }

    private fun draw(codepoint: Int, look: Int, scale: Float): GlyphPicture? = synchronized(plain.face) {
        if (closed) return null
        val bold = look and ScaledGlyph.BOLD != 0
        val italic = look and ScaledGlyph.ITALIC != 0
        if (bold && heavy != null && heavy.has(codepoint)) return heavy.draw(codepoint, scale, bold = false, italic)
        try {
            plain.draw(codepoint, scale, bold, italic)
        } finally {
            val pixels = (LetterFace.SIZE * this.scale).roundToInt()
            FreeType.FT_Set_Pixel_Sizes(plain.face, pixels, pixels)
        }
    }

    fun report(codepoint: Int, error: RuntimeException) {
        if (reported) return
        reported = true
        logger.warn("Cannot draw character {} of the Minecraft font", codepoint, error)
    }

    override fun close() = synchronized(plain.face) {
        closed = true
        gui.close()
        world.close()
        heavy?.close()
        super.close()
    }

    companion object {
        private const val ATLAS = 254
        private const val BOX = 8
        const val WORLD_ATLAS = 2048
        private var opened = 0

        /** True while Minecraft creates an atlas for text in the world. */
        @JvmStatic
        var smoothAtlas = false
            private set

        private fun atlas(name: String) =
            GlyphStitcher(Minecraft.getInstance().textureManager, Identifier.fromNamespaceAndPath("tapestry", "font/$name/${opened++}"))

        /** Icons, private characters and special spacing keep their resource pack glyphs. */
        fun text(codepoint: Int): Boolean = codepoint in 32..126 || Character.isLetterOrDigit(codepoint) ||
            when (Character.getType(codepoint).toByte()) {
                Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.DASH_PUNCTUATION,
                Character.START_PUNCTUATION, Character.END_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION,
                Character.FINAL_QUOTE_PUNCTUATION, Character.OTHER_PUNCTUATION, Character.CURRENCY_SYMBOL -> true
                else -> false
            }

        /** The provider closes the faces, so both are closed here only when it cannot start. */
        fun open(plain: ByteArray, heavy: ByteArray?, scale: Int): GameGlyphs {
            val faces = ArrayList<LetterFace>()
            try {
                faces += LetterFace.open(plain)
                if (heavy != null) faces += LetterFace.open(heavy)
                return GameGlyphs(faces[0], faces.getOrNull(1), scale)
            } catch (error: Throwable) {
                faces.forEach(LetterFace::close)
                throw error
            }
        }
    }
}
