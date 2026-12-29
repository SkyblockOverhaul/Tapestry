package net.sbo.tapestry.library

/** Finds the bold file beside a font by its name, like `Roboto-Bold.ttf` for `Roboto-Regular.ttf`. */
internal object BoldFile {
    private val bold = listOf("bold", "bd")
    private val plain = listOf("regular", "medium", "normal", "book")

    /** Null when there is none or when the font is bold itself. */
    fun of(name: String, files: Collection<String>): String? {
        val own = family(name)
        return files.firstOrNull { file ->
            val title = letters(file)
            file != name && bold.any { title.length > it.length && title.endsWith(it) && title.removeSuffix(it) == own }
        }
    }

    private fun family(name: String): String {
        val title = letters(name)
        return plain.firstOrNull { title.length > it.length && title.endsWith(it) }?.let(title::removeSuffix) ?: title
    }

    private fun letters(name: String) = name.substringBeforeLast('.').lowercase().filter(Char::isLetterOrDigit)
}
