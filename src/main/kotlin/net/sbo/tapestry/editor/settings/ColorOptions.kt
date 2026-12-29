package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.menu.color.ColorSpread
import net.sbo.tapestry.editor.menu.color.StyleColors
import net.sbo.tapestry.editor.menu.color.colorChoice
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div

/** The colors of the list. They keep their place while one of them changes, and are read again when the styles changed in another way. */
private class ColorRows {
    /**
     * @property tone The color at the last reading.
     * @property uses Without the hidden places, so 0 when all of them are hidden.
     */
    class Row(val tone: String, var color: String, val uses: Int)

    var rows = emptyList<Row>()
        private set
    private var styles: Map<String, ElementStyle>? = null
    private var hidden = emptySet<String>()

    /** The order counts hidden places too, so a color never moves away while the user hides its places. */
    fun follow(next: Map<String, ElementStyle>, away: Set<String>) {
        if (next === styles && away == hidden) return
        styles = next
        hidden = away
        val shown = StyleColors.all(next, away).toMap()
        rows = StyleColors.all(next).map { (tone, _) -> Row(tone, tone + "ff", shown[tone] ?: 0) }
    }

    /** Two rows can have the same color by now, so the next [follow] reads all of them again. */
    fun forget() {
        styles = null
    }

    fun changed(row: Row, color: String, next: Map<String, ElementStyle>) {
        row.color = color
        styles = next
    }
}

/** The styles and the hidden places are only here so the list draws again after a change. */
private data class ColorsView(val panel: EditorPanel, val styles: Map<String, ElementStyle>, val hidden: Set<String>)

/** Every color the user set anywhere. A new one replaces it in all places. */
internal fun NodeBuilder.colorOptions(panel: EditorPanel) =
    colors(ColorsView(panel, panel.screen.settings.styles, panel.screen.settings.hiddenColors))

private val colors = component<ColorsView>("ColorOptions") { (panel, styles, hidden) ->
    val screen = panel.screen
    val list = useRef(ColorRows()).current
    var closed by useState(0)
    var all by useState(false)
    list.follow(styles, hidden)
    div(className = "help-detail color-note") {
        +if (list.rows.isEmpty()) "The colors you change show up here."
        else "All the colors you set. Pick a new one and it changes everywhere. Right click one to see where it is used and to hide single places."
    }
    val away = list.rows.count { it.uses == 0 }
    if (list.rows.isNotEmpty()) div(className = "color-list") {
        for (row in list.rows) if (all || row.uses > 0) colorEntry(ColorEntry(panel, row.tone, row.color, row.uses, ColorSpread(screen, onClose = {
            list.forget()
            closed++
        }) { list.changed(row, it, screen.settings.styles) }), key = row.tone)
    }
    if (away > 0) div(className = "color-note") {
        chip(if (all) "Hide $away again" else "Show $away hidden", all, "Colors you hid in every place") { all = !all }
    }
}

private data class ColorEntry(val panel: EditorPanel, val tone: String, val color: String, val uses: Int, val spread: ColorSpread)

private val colorEntry = component<ColorEntry>("ColorEntry") { entry ->
    val ref = useElementRef()
    val count = useElementRef()
    var open by useState(false)
    div(className = "color-use" + if (entry.uses == 0) " concealed" else "", ref = ref, onContextMenu = { open = true }) {
        colorChoice(entry.color, disabled = entry.uses == 0, spread = entry.spread) { _, _ -> }
        button(className = "color-count", title = "Show where it is used", ref = count, onClick = { open = !open }) { +"${entry.uses}x" }
    }
    if (open) colorUses(ColorUses(entry.panel, entry.tone, ref, count) { open = false })
}
