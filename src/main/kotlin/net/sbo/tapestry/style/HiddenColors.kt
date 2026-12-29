package net.sbo.tapestry.style

/**
 * The entries of [net.sbo.tapestry.api.editor.EditorSettings.hiddenColors]. Each one starts with the id of its element, so it has to go or get a new name
 * together with the styles of that element.
 */
internal object HiddenColors {
    private const val SPLIT = '|'

    fun id(element: String, part: String, key: String) = "$element$SPLIT$part$SPLIT$key"

    /** Keeps the entries of the elements [stays] is true for. */
    fun filter(hidden: Set<String>, stays: (element: String) -> Boolean): Set<String> = hidden.filterTo(LinkedHashSet()) { stays(it.substringBefore(SPLIT)) }

    /** Moves every entry to the element that [name] returns for its own. */
    fun rename(hidden: Set<String>, name: (element: String) -> String): Set<String> = hidden.mapTo(LinkedHashSet()) { entry ->
        val element = entry.substringBefore(SPLIT)
        name(element) + entry.substring(element.length)
    }
}
