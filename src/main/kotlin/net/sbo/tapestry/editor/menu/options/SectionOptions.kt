package net.sbo.tapestry.editor.menu.options

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.check
import net.sbo.tapestry.editor.menu.color.ColorSpread
import net.sbo.tapestry.editor.menu.color.StyleColors
import net.sbo.tapestry.editor.menu.style.StyleChanges
import net.sbo.tapestry.editor.menu.style.StyleRow
import net.sbo.tapestry.editor.menu.style.customize
import net.sbo.tapestry.editor.menu.style.styleRows
import net.sbo.tapestry.editor.toggled
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder

/** The scoreboard sections. Only the currencies have the switch for their changes. */
internal fun NodeBuilder.sections(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    val prefs = screen.settings
    val style = prefs.styles[target.editorId].orEmpty()
    val selected = Section.entries.firstOrNull { it.name == panel.menu.section }
    val rows = Section.ordered(prefs.scoreOrder).filter { it.widgetPlace.isEmpty() || it.name in prefs.tabSections }.map { section ->
        val own = style[section.part]
        val color = own?.get(StyleProp.COLOR.key) ?: style[Looks.ROWS]?.get(StyleProp.COLOR.key) ?: section.color
        StyleRow(section.name, section.title, if (section.optional) section.name in prefs.tabSections else section.name !in prefs.hiddenSections, StyleChanges.changed(target, section.part, style), color)
    }
    styleRows(panel, "sections", "Style every line at once", StyleChanges.changed(target, Looks.ROWS, style), rows,
        { key, color, done -> screen.restyle(target, Section.valueOf(key).part, StyleProp.COLOR, color, done) },
        { key -> ColorSpread(screen, StyleColors.Place(target.editorId, Section.valueOf(key).part, StyleProp.COLOR)) },
        { key ->
            val settings = screen.settings
            screen.configure(if (Section.valueOf(key).optional) settings.copy(tabSections = settings.tabSections.toggled(key))
            else settings.copy(hiddenSections = settings.hiddenSections.toggled(key)))
        }) {
        if (selected in Section.gaining) check("Show changes (+20)", prefs.showCoinGains, "What came or went in the last seconds, for all of your currencies") {
            screen.configure(screen.settings.copy(showCoinGains = !screen.settings.showCoinGains))
        }
        boardContent(screen, selected)
        customize(screen, target, Looks.sectionPart(selected, style[Looks.ROWS].orEmpty()))
    }
}
