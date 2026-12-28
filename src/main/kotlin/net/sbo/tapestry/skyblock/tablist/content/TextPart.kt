package net.sbo.tapestry.skyblock.tablist.content

import net.minecraft.network.chat.Style
import net.sbo.tapestry.skyblock.tablist.ServerPalette

/**
 * One run of text with the look the server gave it.
 *
 * @property color The color as 0xRRGGBB. Null is the default color.
 * @property native The style of characters of another Minecraft font, like a logo. Only Minecraft can draw those. Null for all others.
 */
internal data class TextPart(
    val text: String,
    val color: Int? = null,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underlined: Boolean = false,
    val struck: Boolean = false,
    val native: Style? = null
) {
    fun css(override: String?) = buildString {
        if (override != null) append("color: ").append(override).append("; ")
        else if (color != null) append("color: ").append("#%06x".format(color)).append("; ")
        if (bold) append("font-weight: bold; ")
        if (italic) append("font-style: italic; ")
        if (underlined && struck) append("text-decoration: underline line-through; ")
        else if (underlined) append("text-decoration: underline; ")
        else if (struck) append("text-decoration: line-through; ")
    }

    companion object {
        /** The colors go through the [ServerPalette], so they look like Minecraft draws them. */
        fun of(text: String, style: Style, native: Style? = null) = TextPart(text, style.color?.let { ServerPalette.of(it.value and 0xFFFFFF) },
            style.isBold, style.isItalic, style.isUnderlined, style.isStrikethrough, native)
    }
}
