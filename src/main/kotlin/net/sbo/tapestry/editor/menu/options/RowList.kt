package net.sbo.tapestry.editor.menu.options

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.skyblock.tablist.content.TabContent
import net.sbo.tapestry.vanilla.VanillaHud

/** A menu tab with rows that reorder by dragging, like the scoreboard sections or the tab list widgets. */
internal enum class RowList {
    SCOREBOARD {
        override fun keys(settings: EditorSettings) = Section.ordered(settings.scoreOrder).map { it.name }
        override fun reorder(settings: EditorSettings, keys: List<String>) = settings.copy(scoreOrder = keys)
    },
    TAB_LIST {
        override fun keys(settings: EditorSettings) = TabList.rows(settings)
        override fun reorder(settings: EditorSettings, keys: List<String>) = settings.copy(tabOrder = TabContent.reorder(settings.tabOrder, keys))
    };

    abstract fun keys(settings: EditorSettings): List<String>

    abstract fun reorder(settings: EditorSettings, keys: List<String>): EditorSettings

    companion object {
        fun of(target: EditorTarget?) = when {
            target == null -> null
            target === SkyBlockHud.board -> SCOREBOARD
            target === VanillaHud.playerList && TabList.enabled -> TAB_LIST
            else -> null
        }
    }
}
