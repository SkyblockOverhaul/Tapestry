package net.sbo.tapestry.skyblock.scoreboard.transfer

import net.sbo.tapestry.skyblock.text.ColorCodes
import net.sbo.tapestry.skyblock.text.ServerColors

/** Turns the text of Custom Scoreboard into one with `&` codes. It is written with tags like `<gold><bold>`, older files have codes. */
internal object TagText {
    private val tag = Regex("<(/?)([a-z_]+)(?: ([^<>]*))?>")
    private val hex = Regex("#[0-9a-fA-F]{6}")
    private val loose = Regex("""(?:\s*(?<!&)&[0-9a-fk-or])+\s*$""")
    private val colors = mapOf(
        "black" to '0', "dark_blue" to '1', "dark_green" to '2', "dark_aqua" to '3', "dark_red" to '4', "dark_purple" to '5', "gold" to '6', "gray" to '7',
        "dark_gray" to '8', "blue" to '9', "green" to 'a', "aqua" to 'b', "red" to 'c', "light_purple" to 'd', "yellow" to 'e', "white" to 'f'
    )
    private val formats = mapOf("obfuscated" to 'k', "bold" to 'l', "strikethrough" to 'm', "underlined" to 'n', "italic" to 'o')

    private class Open(val name: String, val code: Char?)

    /** @param unknown Runs for every opened tag that has no code, like a gradient. */
    fun convert(text: String, unknown: () -> Unit): String {
        val open = ArrayList<Open>()
        val result = StringBuilder()
        var from = 0
        fun formats() = open.filter { it.code in formats.values }.joinToString("") { "&${it.code}" }
        fun color() = open.lastOrNull { it.code != null && it.code !in formats.values }?.let { "&${it.code}" }.orEmpty()
        for (found in tag.findAll(text)) {
            result.append(codes(text.substring(from, found.range.first)))
            from = found.range.last + 1
            val (slash, name, argument) = found.destructured
            if (slash.isEmpty()) {
                val code = formats[name] ?: colors[name] ?: if (name == "color") nearest(argument.trim()) else null
                open += Open(name, code)
                if (code == null) unknown() else result.append('&').append(code).append(if (name in formats) "" else formats())
            } else {
                val at = open.indexOfLast { it.name == name }
                if (at >= 0 && open.removeAt(at).code != null) result.append("&r").append(color()).append(formats())
            }
        }
        return result.append(codes(text.substring(from))).toString().replace(loose, "")
    }

    fun codes(text: String) = text.replace(ColorCodes.SIGN, '&').replace("&&", "&")

    private fun nearest(color: String) = if (hex.matches(color)) ServerColors.nearest(color.drop(1).toInt(16)) else colors[color]
}
