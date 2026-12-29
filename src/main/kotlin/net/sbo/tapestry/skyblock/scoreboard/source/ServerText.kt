package net.sbo.tapestry.skyblock.scoreboard.source

import net.minecraft.network.chat.Component
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.skyblock.text.ColorCodes
import net.sbo.tapestry.skyblock.text.ServerColors
import net.sbo.tapestry.vanilla.text.forEachStyled

/** Writes the look of a server text as color codes, because the scoreboard works with plain lines. */
internal object ServerText {
    fun coded(text: Component): String {
        val out = StringBuilder()
        var last = ""
        text.forEachStyled { style, part ->
            val color = style.color?.let { "${ColorCodes.SIGN}${ServerColors.nearest(it.value and 0xFFFFFF)}" }.orEmpty()
            val codes = "${ColorCodes.SIGN}r" + color + if (style.isBold) "${ColorCodes.SIGN}l" else ""
            if (part.isNotEmpty()) {
                if (codes != last) out.append(codes)
                last = codes
                out.append(part)
            }
        }
        return out.toString()
    }

    /** Every line by its plain text. */
    fun byPlain(lines: Iterable<Component>): Map<String, String> = lines.associate { line ->
        val text = coded(line)
        LineFormat.stripFormatting(text).trim() to text
    }
}
