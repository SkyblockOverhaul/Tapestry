package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.menu.color.StyleColors
import net.sbo.tapestry.editor.menu.style.StyleChanges
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.style.Looks

/**
 * One place with a color as the user reads it.
 *
 * @property id What [net.sbo.tapestry.api.editor.EditorSettings.hiddenColors] stores.
 * @property open Goes to the setting. Null while the element is off, its color is only kept for later.
 */
internal class ColorPlace(val id: String, val element: String, val setting: String, val open: (() -> Unit)?) {
    companion object {
        fun of(panel: EditorPanel, place: StyleColors.Place): ColorPlace {
            val screen = panel.screen
            val target = screen.elements.items.firstOrNull { it.editorId == place.element }
            val part = target?.let { StyleChanges.part(it, place.part, screen.settings.styles[place.element].orEmpty()) }
            if (target == null || part == null) return ColorPlace(place.id, target?.label ?: name(place.element), "${place.prop.title}, off now", null)
            return ColorPlace(place.id, target.label, "${part.title} > ${part.title(place.prop)}") { open(panel, target, place.part) }
        }

        private fun name(id: String) = id.substringAfter(':').replace('-', ' ').replace('_', ' ').replaceFirstChar(Char::uppercase)

        private fun open(panel: EditorPanel, target: EditorTarget, part: String) {
            panel.closeCover()
            if (target.styleParts.any { it.key == part }) return panel.jump(target, part)
            val row = if (target === SkyBlockHud.board) Section.entries.firstOrNull { it.part == part }?.name else TabList.keyOf(part)
            panel.jump(target, Looks.SECTIONS, row)
            if (row == null) panel.menu.section = null
        }
    }
}
