package net.sbo.tapestry.editor.menu.options

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.menu.color.ColorSpread
import net.sbo.tapestry.editor.menu.color.StyleColors
import net.sbo.tapestry.editor.menu.style.StyleChanges
import net.sbo.tapestry.editor.menu.style.StyleRow
import net.sbo.tapestry.editor.menu.style.customize
import net.sbo.tapestry.editor.menu.style.styleRows
import net.sbo.tapestry.editor.toggled
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.skyblock.tablist.content.TabContent
import net.sbo.weaveui.core.dsl.NodeBuilder

/** The cards of the tab list. Widgets of other islands join the list once they were seen. */
internal fun NodeBuilder.tabWidgets(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    val prefs = screen.settings
    val style = prefs.styles[target.editorId].orEmpty()
    val shared = style[TabList.WIDGETS]
    val keys = TabList.rows(prefs)
    val rows = keys.map { key ->
        val own = style[TabList.part(key)]
        val color = own?.get(StyleProp.TITLE_COLOR.key) ?: shared?.get(StyleProp.TITLE_COLOR.key).takeIf { key != TabContent.PLAYERS }
        StyleRow(key, TabContent.title(key), key !in prefs.hiddenTabWidgets, StyleChanges.changed(target, TabList.part(key), style), color ?: TabList.serverColor(key, StyleProp.TITLE_COLOR))
    }
    styleRows(panel, "widgets", "Style every widget at once", StyleChanges.changed(target, TabList.WIDGETS, style), rows,
        { key, color, done -> screen.restyle(target, TabList.part(key), StyleProp.TITLE_COLOR, color, done) },
        { key -> ColorSpread(screen, StyleColors.Place(target.editorId, TabList.part(key), StyleProp.TITLE_COLOR)) },
        { key -> screen.configure(screen.settings.copy(hiddenTabWidgets = screen.settings.hiddenTabWidgets.toggled(key))) }) {
        customize(screen, target, TabList.widgetPart(panel.menu.section?.takeIf { it in keys }, shared.orEmpty()))
    }
}
