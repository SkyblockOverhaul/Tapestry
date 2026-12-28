package net.sbo.tapestry.skyblock.statbars.view

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.ServerIcons.tinted
import net.sbo.tapestry.skyblock.statbars.stat.Reading
import net.sbo.tapestry.skyblock.statbars.stat.Stat
import net.sbo.tapestry.skyblock.statbars.view.StatTrack.track
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.IconStyle
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.span

private const val ICON_GAP = 3

private const val VALUE_SIZE = 8

/**
 * Adds the document of one stat. Runs only when the value, the mode or the style changed.
 * The icon sits left of the value or the bar. It takes no height in the layout, so it never moves them.
 * The root is keyed on the style revision, so a reset value never lingers in the DOM.
 *
 * @param label Null leaves out the name and the icon.
 */
internal fun NodeBuilder.statView(stat: Stat, reading: Reading, mode: StatMode, label: String?, look: ElementLook) {
    val tint = stat.color
    val hearts = mode.hearts && stat == Stat.HEALTH
    val bar = mode != StatMode.TEXT
    val labelMode = look.value(Looks.NAME, StyleProp.LABEL) ?: "text"
    val symbol = if (label != null && labelMode != "text") stat.symbol else null
    val name = if (label != null && labelMode != "icon") label else null
    val nameStyle = look.css(Looks.NAME)
    val iconSize = look.length(Looks.NAME, StyleProp.ICON_SIZE) ?: Looks.ICON_SIZE
    val beside = if (symbol != null && !mode.value) iconSize + ICON_GAP else 0
    val width = if (hearts) heartsFrame(look, beside) else StatTrack.measure(look, bar, beside)
    val frame = "color: $tint; " + look.css(Looks.FRAME) + "width: " + width + "px;"
    fun NodeBuilder.graphic() = if (hearts) hearts(reading, look) else if (bar) track(stat, reading, tint, look) else Unit
    fun NodeBuilder.valueLine() {
        if (mode.value) div(className = "stat-value", style = look.css(Looks.VALUE)) { value(stat, reading, look) }
    }
    fun NodeBuilder.nameLine() {
        if (name != null) div(className = "stat-name", style = nameStyle) { tinted(name, look.value(Looks.NAME, StyleProp.COLOR)) }
    }
    div(className = "stat", style = frame, key = look.revision) {
        if (symbol == null) {
            valueLine()
            nameLine()
            graphic()
            return@div
        }
        div(className = "stat-line") {
            val source = if (look.value(Looks.NAME, StyleProp.ICON_OUTLINE) == "true") stat.outlined else stat.icon
            img(source, className = "stat-icon", alt = symbol, style = nameStyle + IconStyle.css(look, Looks.NAME, iconSize, Looks.VALUE.takeIf { mode.value }, VALUE_SIZE))
            if (mode.value) valueLine() else graphic()
        }
        if (mode.value) graphic()
        nameLine()
    }
}

/** The value text. With absorption the current value takes the absorption color and the maximum keeps the value color. */
private fun NodeBuilder.value(stat: Stat?, reading: Reading, look: ElementLook) {
    val slash = reading.text.indexOf('/')
    if (slash < 0 || !StatTrack.absorbed(stat, reading)) {
        tinted(reading.text, look.value(Looks.VALUE, StyleProp.COLOR))
        return
    }
    span(style = "color: " + StatTrack.absorption(look) + ";") { +reading.text.substring(0, slash) }
    +reading.text.substring(slash)
}
