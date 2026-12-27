package net.sbo.tapestry.editor.panel

import net.sbo.tapestry.api.Tapestry
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.input

/** The search of the panel. The typed text and the text the list is filtered by are apart, because the list follows a bit later. */
internal class PanelSearch {
    private var query = ""

    var search = ""
        private set

    private var searchAt = 0L

    /** Changes when the search is cleared from outside. The search box is keyed on it and starts empty again. */
    var version = 0
        private set

    val box = component("TapestrySearch") {
        var text by useState(query)
        input(className = "search", placeholder = if (Tapestry.enabled) "Search features, elements and settings" else "Find an element", value = text, onInput = {
            text = it.value
            query = it.value
            searchAt = System.nanoTime() + 100_000_000L
        })
    }

    /** Applies the typed text once the user paused for 100 ms. Runs every frame. True when the list has to be built again. */
    fun settle(): Boolean {
        if (searchAt == 0L || System.nanoTime() < searchAt) return false
        search = query.trim()
        searchAt = 0L
        return true
    }

    fun hides(label: String) = !label.contains(query.trim(), ignoreCase = true) || !label.contains(search, ignoreCase = true)

    fun clear() {
        query = ""
        search = ""
        searchAt = 0L
        version++
    }
}
