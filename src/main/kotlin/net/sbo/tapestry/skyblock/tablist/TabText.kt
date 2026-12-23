package net.sbo.tapestry.skyblock.tablist

import com.mojang.authlib.GameProfile
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import java.util.Optional

/** One run of text with the look the server gave it. A null [color] is the default color. */
internal data class TextPart(
    val text: String,
    val color: Int? = null,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underlined: Boolean = false,
    val struck: Boolean = false
) {
    /** Inline CSS. An [override] replaces the server color. */
    fun css(override: String?) = buildString {
        if (override != null) append("color: ").append(override).append("; ")
        else if (color != null) append("color: ").append("#%06x".format(color)).append("; ")
        if (bold) append("font-weight: bold; ")
        if (italic) append("font-style: italic; ")
        if (underlined && struck) append("text-decoration: underline line-through; ")
        else if (underlined) append("text-decoration: underline; ")
        else if (struck) append("text-decoration: line-through; ")
    }
}

/** One entry of the player list. [profile] draws the head. Equal lists need no rebuild. */
internal class TabLine(val parts: List<TextPart>, val profile: GameProfile? = null) {
    val raw = parts.joinToString("") { it.text }
    val text = raw.trim()
    val blank get() = text.isEmpty()
    val indented get() = raw.isNotEmpty() && raw[0].isWhitespace()

    /** The characters from [from] until [until] with their look, without outer spaces. */
    fun cut(from: Int, until: Int = raw.length): List<TextPart> {
        var start = from.coerceIn(0, raw.length)
        var end = until.coerceIn(start, raw.length)
        while (start < end && raw[start].isWhitespace()) start++
        while (end > start && raw[end - 1].isWhitespace()) end--
        val result = ArrayList<TextPart>(parts.size)
        var at = 0
        for (part in parts) {
            val a = maxOf(start - at, 0)
            val b = minOf(end - at, part.text.length)
            if (a < b) result += if (a == 0 && b == part.text.length) part else part.copy(text = part.text.substring(a, b))
            at += part.text.length
        }
        return result
    }

    override fun equals(other: Any?) = other is TabLine && other.parts == parts && other.profile === profile

    override fun hashCode() = parts.hashCode()

    companion object {
        private const val COLOR_CODES = "0123456789abcdef"

        /** Reads a component. Section codes inside the text become styles too. */
        fun of(component: Component, profile: GameProfile? = null): TabLine {
            val parts = ArrayList<TextPart>()
            component.visit(FormattedText.StyledContentConsumer<Unit> { style, text ->
                if (text.isNotEmpty()) split(style, text, parts)
                Optional.empty()
            }, Style.EMPTY)
            return TabLine(parts, profile)
        }

        private fun split(base: Style, text: String, out: MutableList<TextPart>) {
            var style = base
            var from = 0
            var i = text.indexOf('§')
            while (i >= 0 && i + 1 < text.length) {
                add(style, text.substring(from, i), out)
                val format = ChatFormatting.getByCode(text[i + 1])
                if (format != null) style = when {
                    format == ChatFormatting.RESET -> base
                    text[i + 1].lowercaseChar() in COLOR_CODES -> Style.EMPTY.withColor(format)
                    else -> style.applyFormat(format)
                }
                from = i + 2
                i = text.indexOf('§', from)
            }
            add(style, text.substring(from), out)
        }

        /** Neighbors with the same look join, so a line has as few runs as possible. */
        private fun add(style: Style, text: String, out: MutableList<TextPart>) {
            if (text.isEmpty()) return
            val part = TextPart(text, style.color?.let { ServerPalette.of(it.value and 0xFFFFFF) }, style.isBold, style.isItalic, style.isUnderlined, style.isStrikethrough)
            val last = out.lastOrNull()
            if (last != null && last.copy(text = text) == part) out[out.lastIndex] = last.copy(text = last.text + text)
            else out += part
        }
    }
}
