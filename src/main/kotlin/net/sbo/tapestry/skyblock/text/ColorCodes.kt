package net.sbo.tapestry.skyblock.text

/** The color codes of Minecraft in the own texts of the user, written as `&a` because nobody can type the real sign in the game. */
internal object ColorCodes {
    const val SIGN = '\u00a7'

    /** Only small letters count, so `R&D` stays a word. */
    private val code = Regex("&(&|[0-9a-fk-or])")

    /** Two signs in a row give one that stays in the text. */
    fun paint(text: String): String {
        if ('&' !in text) return text
        return code.replace(text) { if (it.value == "&&") "&" else SIGN + it.groupValues[1] }
    }

    fun endsWithCode(text: String) = text.length > 1 && code.matches(text.takeLast(2)) && !text.endsWith("&&")
}
