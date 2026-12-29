package net.sbo.tapestry.library.font

import com.mojang.blaze3d.font.GlyphProvider
import java.util.function.Consumer

/** Looks at glyph coverage once on the first opt-in. Sheets with only icons or spacing keep their own providers. */
internal class ModFont(path: String, providers: List<GlyphProvider.Conditional>, private val apply: Consumer<GlyphProvider?>) {
    private val text by lazy(LazyThreadSafetyMode.NONE) {
        textName(path) && providers.any { textCoverage(it.provider().supportedGlyphs) }
    }
    private var replaced = false

    fun replace(font: GlyphProvider?) {
        if (font == null && !replaced || !text) return
        replaced = font != null
        apply.accept(font)
    }

    companion object {
        private const val MIN_CHARACTERS = 8

        fun textName(path: String) = !path.contains("icon") && !path.contains("symbol") && !path.contains("emoji")

        fun textCoverage(codes: Iterable<Int>): Boolean {
            var count = 0
            for (code in codes) if (Character.isLetterOrDigit(code) && ++count >= MIN_CHARACTERS) return true
            return false
        }
    }
}
