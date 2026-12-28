package net.sbo.tapestry.skyblock.tablist.content

import com.mojang.authlib.GameProfile
import net.minecraft.ChatFormatting
import net.minecraft.client.multiplayer.PlayerInfo
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FontDescription
import net.minecraft.network.chat.Style
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.vanilla.text.forEachStyled

/**
 * One entry of the player list. Equal lists need no rebuild.
 *
 * @property profile For the head. Null for texts that are no entry.
 * @property moving The entry behind a name whose colors a host moves. Such lines are equal while their text stays the same.
 */
internal class TabLine(val parts: List<TextPart>, val profile: GameProfile? = null, val moving: PlayerInfo? = null) {
    val raw = parts.joinToString("") { it.text }
    val text = raw.trim()
    val blank get() = text.isEmpty()
    val indented get() = raw.isNotEmpty() && raw[0].isWhitespace()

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

    /** The position of the colon between label and value, or -1. A time like `4:50` has none. */
    fun colon() = raw.indexOf(':').takeIf { it > 0 && (it == raw.lastIndex || raw[it + 1].isWhitespace()) } ?: -1

    override fun equals(other: Any?) = other is TabLine && other.profile === profile && other.moving === moving &&
        if (moving != null) other.raw == raw else other.parts == parts

    override fun hashCode() = raw.hashCode()

    companion object {
        private const val COLOR_CODES = "0123456789abcdef"

        fun of(component: Component, profile: GameProfile? = null, moving: PlayerInfo? = null): TabLine {
            val parts = ArrayList<TextPart>()
            component.forEachStyled { style, text -> if (text.isNotEmpty()) split(style, text, parts) }
            return TabLine(parts, profile, moving)
        }

        /** Cuts [text] at its section codes. The code for reset goes back to the [base] style. */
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
            val native = style.takeIf { it.font != FontDescription.DEFAULT && Tapestry.host?.dropOf(it) ?: 0 == 0 }
            val part = TextPart.of(text, style, native)
            val last = out.lastOrNull()
            if (last != null && last.copy(text = text) == part) out[out.lastIndex] = last.copy(text = last.text + text)
            else out += part
        }
    }
}
