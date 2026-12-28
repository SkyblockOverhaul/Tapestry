package net.sbo.tapestry.editor.menu.options

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.check
import net.sbo.tapestry.editor.menu.style.StyleChanges
import net.sbo.tapestry.editor.menu.style.StyleRow
import net.sbo.tapestry.editor.menu.style.customize
import net.sbo.tapestry.editor.menu.style.styleRows
import net.sbo.tapestry.editor.toggled
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder

/** The scoreboard sections. Only Purse and Bits show the coin gains switch, because it only changes those two lines. */
internal fun NodeBuilder.sections(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    val prefs = screen.settings
    val style = prefs.styles[target.editorId].orEmpty()
    val selected = Section.entries.firstOrNull { it.name == panel.menu.section }
    val rows = Section.ordered(prefs.scoreOrder).map { section ->
        val own = style[section.part]
        val color = own?.get(StyleProp.COLOR.key) ?: style[Looks.ROWS]?.get(StyleProp.COLOR.key) ?: section.color
        StyleRow(section.name, section.title, if (section.tab) section.name in prefs.tabSections else section.name !in prefs.hiddenSections, StyleChanges.changed(target, section.part, style), color)
    }
    styleRows(panel, "sections", "Style every line at once", StyleChanges.changed(target, Looks.ROWS, style), rows,
        { key, color, done -> screen.restyle(target, Section.valueOf(key).part, StyleProp.COLOR, color, done) },
        { key ->
            val settings = screen.settings
            screen.configure(if (Section.valueOf(key).tab) settings.copy(tabSections = settings.tabSections.toggled(key))
            else settings.copy(hiddenSections = settings.hiddenSections.toggled(key)))
        }) {
        if (selected in Section.gaining) check("Show coin gains (+20)", prefs.showCoinGains, "The (+20) after Purse and Bits") {
            screen.configure(screen.settings.copy(showCoinGains = !screen.settings.showCoinGains))
        }
        customize(screen, target, Looks.sectionPart(selected, style[Looks.ROWS].orEmpty()))
    }
}
