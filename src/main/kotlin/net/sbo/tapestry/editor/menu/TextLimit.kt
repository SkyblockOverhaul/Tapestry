package net.sbo.tapestry.editor.menu

/** Cuts a text to a length. An emoji at the end is never cut in half, because half of one cannot be saved. */
internal fun String.limited(limit: Int): String {
    val cut = take(limit)
    return if (cut.isNotEmpty() && cut.last().isHighSurrogate()) cut.dropLast(1) else cut
}
