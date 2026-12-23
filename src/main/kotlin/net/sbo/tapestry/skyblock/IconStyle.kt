package net.sbo.tapestry.skyblock

import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.StyleProp
import kotlin.math.floor

/**
 * The CSS of an icon beside a value or a bar. Negative margins cancel the icon height, so the line keeps the height of its text.
 * The icon centers on the digits. Inter digits sit in the middle of their line box. A Minecraft line is 9 units high and its digits
 * fill units 0.5 to 7.5, so their center lies one sixteenth of the font size above the middle.
 * Half pixels round to the pixels of the screen and not to GUI pixels, else an icon with an odd size sits visibly too high.
 */
internal object IconStyle {
    /** Height of the digits as a share of the font size. */
    private const val DIGITS = 0.727f

    /** Height of the drawn shape as a share of the icon size. The SVGs keep some room around it. */
    private const val SHAPE = 0.8f

    /** A hard shadow like the one of texts. */
    const val SHADOW = " filter: drop-shadow(1px 1px 0px rgba(0, 0, 0, 0.75));"

    /** [font] is the font size of the text beside the icon, or 0 beside a bar. [align] says where the text sits along the icon. */
    fun css(size: Int, font: Int, minecraft: Boolean, align: String?, shadow: Boolean): String {
        val scale = Minecraft.getInstance().window.guiScale.toFloat().coerceAtLeast(1f)
        val above = floor(above(size, font, minecraft, align) * scale) / scale
        return "width: ${size}px; height: ${size}px; margin-top: ${-above}px; margin-bottom: ${above - size}px;" + if (shadow) SHADOW else ""
    }

    /** How much of the icon lies above the middle of the line, in GUI px. */
    fun above(size: Int, font: Int, minecraft: Boolean, align: String?): Float {
        val middle = size / 2f + if (minecraft) font / 16f else 0f
        if (font == 0) return middle
        val room = ((size * SHAPE - font * DIGITS) / 2f).coerceAtLeast(0f)
        return when (align) {
            "top" -> middle - room
            "bottom" -> middle + room
            else -> middle
        }
    }

    /** The icon of [part] beside the text of [text]. A null [text] is a bar. */
    fun css(look: ElementLook, part: String, size: Int, text: String?, defaultFont: Int): String {
        val font = if (text == null) 0 else look.value(text, StyleProp.SIZE)?.toIntOrNull()?.coerceIn(StyleProp.SIZE.min, StyleProp.SIZE.max) ?: defaultFont
        val minecraft = text != null && look.value(text, StyleProp.FONT) == "minecraft"
        return css(size, font, minecraft, look.value(part, StyleProp.TEXT_ALIGN), look.value(part, StyleProp.SHADOW) == "true")
    }
}
