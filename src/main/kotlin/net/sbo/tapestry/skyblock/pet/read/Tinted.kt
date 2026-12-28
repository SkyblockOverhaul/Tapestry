package net.sbo.tapestry.skyblock.pet.read

import net.minecraft.network.chat.Component
import net.sbo.tapestry.skyblock.text.ColorCodes
import net.sbo.tapestry.vanilla.text.forEachStyled

/** A line without its codes that still knows the color code of every character. A space stands for no known color. */
internal class Tinted private constructor(val text: String, private val colors: String) {
    fun color(at: Int) = colors.getOrElse(at) { NONE }

    fun trimmed(): Tinted {
        val start = text.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
        return Tinted(text.trim(), colors.substring(start))
    }

    fun lines(): List<Tinted> {
        var at = 0
        return text.split('\n').map { line -> Tinted(line, colors.substring(at, at + line.length)).also { at += line.length + 1 } }
    }

    /** With the color code of the first character in front. */
    fun coded() = if (color(0) == NONE) text else ColorCodes.SIGN.toString() + color(0) + text

    private class Builder {
        val text = StringBuilder()
        val colors = StringBuilder()

        fun add(part: String, base: Char) {
            var color = base
            var i = 0
            while (i < part.length) {
                if (part[i] == ColorCodes.SIGN && i + 1 < part.length) {
                    val code = part[i + 1].lowercaseChar()
                    if (code in COLORS) color = code else if (code == 'r') color = base
                    i += 2
                    continue
                }
                text.append(part[i++])
                colors.append(color)
            }
        }

        fun build() = Tinted(text.toString(), colors.toString())
    }

    companion object {
        private const val NONE = ' '
        private const val COLORS = "0123456789abcdef"
        private val codes = COLORS.indices.associate { rgb(it) to COLORS[it] }

        /** Two thirds for every color bit and one third more for the bright half. Only gold breaks the rule. */
        private fun rgb(code: Int): Int {
            val light = if (code >= 8) 85 else 0
            fun channel(bit: Int) = light + if (code and bit != 0) 170 else 0
            val red = channel(4) + if (code == 6) 85 else 0
            return red shl 16 or (channel(2) shl 8) or channel(1)
        }

        fun of(component: Component): Tinted {
            val builder = Builder()
            component.forEachStyled { style, text -> builder.add(text, style.color?.let { codes[it.value and 0xFFFFFF] } ?: NONE) }
            return builder.build()
        }

        fun of(coded: String) = Builder().apply { add(coded, NONE) }.build()
    }
}
