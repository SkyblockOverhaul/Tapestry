package net.sbo.tapestry.style

import kotlin.math.floor
import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.style.StyleProp

/**
 * The CSS of an icon beside a value or a bar. Negative margins cancel the icon height, so the line keeps the height of its text.
 * The icon centers on the digits. Inter digits sit in the middle of their line box. A Minecraft line is 9 units high and its digits
 * fill units 0.5 to 7.5, so their center lies one sixteenth of the font size above the middle.
 * Half pixels round to the pixels of the screen and not to GUI pixels, else an icon with an odd size sits visibly too high.
 */
internal object IconStyle {
    private const val DIGITS = 0.727f
    private const val SHAPE = 0.8f
    const val SHADOW = " filter: drop-shadow(1px 1px 0px rgba(0, 0, 0, 0.75));"

    /** True when icons in a text get a shadow. Beside an outlined text they get one too. */
    fun shades(value: String?) = value != null && value != "false"

    /**
     * Makes the inline CSS of one icon with its size and margins.
     *
     * @param font The font size of the text beside the icon in GUI px, or 0 beside a bar.
     * @param align Where the text sits along the icon: `top`, `bottom` or anything else for the middle.
     */
    fun css(size: Int, font: Int, minecraft: Boolean, align: String?, shadow: Boolean): String {
        val scale = Minecraft.getInstance().window.guiScale.toFloat().coerceAtLeast(1f)
        val above = floor(above(size, font, minecraft, align) * scale) / scale
        return "width: ${size}px; height: ${size}px; margin-top: ${-above}px; margin-bottom: ${above - size}px;" + if (shadow) SHADOW else ""
    }

    /** How much of the icon lies above the middle of the line in GUI px. The parameters are those of [css]. */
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

    /** The same from the style of an element. [text] is the key of the part with the text beside the icon, or null beside a bar. */
    fun css(look: ElementLook, part: String, size: Int, text: String?, defaultFont: Int): String {
        val font = if (text == null) 0 else look.length(text, StyleProp.SIZE) ?: defaultFont
        val minecraft = text != null && look.value(text, StyleProp.FONT) == "minecraft"
        return css(size, font, minecraft, look.value(part, StyleProp.TEXT_ALIGN), look.value(part, StyleProp.SHADOW) == "true")
    }
}
