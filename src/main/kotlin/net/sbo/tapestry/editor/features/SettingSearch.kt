package net.sbo.tapestry.editor.features

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StyleKind
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.EditorWindow
import net.sbo.tapestry.editor.settings.SettingsTab
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.statbars.stat.Stat
import net.sbo.tapestry.spotify.player.SpotifyAction
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.span

/**
 * Finds single settings by name, so nobody has to know in which tab of which element they are. Only features that are on have settings.
 * The stats come last because they all have the same rows. The list is made while something is searched, never per frame.
 */
internal object SettingSearch {
    private const val MAX_RESULTS = 30

    /** One found setting. [place] tells where it is, like `Mana > Bar`. */
    class Result(val place: String, val title: String, val open: (EditorPanel) -> Unit)

    /** The settings whose label contains the text, at most [MAX_RESULTS]. Colors are also found by words like rainbow. */
    fun find(screen: HudEditorScreen, text: String): List<Result> {
        val results = ArrayList<Result>()
        fun add(place: String, title: String, hidden: String = "", open: (EditorPanel) -> Unit) {
            if (results.size < MAX_RESULTS && (title.contains(text, true) || hidden.contains(text, true))) results += Result(place, title, open)
        }
        add("Tapestry settings", "Minecraft font", "global game font inter ttf otf fonts folder") { it.settings(SettingsTab.LOOK) }
        for (feature in Feature.entries.sortedBy { it == Feature.STATS }) {
            if (!feature.on(screen.settings)) continue
            val targets: List<EditorTarget> = if (feature == Feature.STATS) SkyBlockHud.stats.filterIndexed { i, _ -> i < Stat.entries.size } else listOfNotNull(feature.target)
            for (target in targets) for (part in target.styleParts) {
                if (part.key == Looks.SECTIONS) continue
                for (prop in part.props) {
                    val hidden = if (prop.kind == StyleKind.COLOR) "rainbow rgb chroma" else ""
                    add("${target.label} > ${part.title}", part.title(prop), hidden) { it.jump(target, part.key) }
                }
            }
            if (feature == Feature.STATS) add("Health", "Effective Health", "ehp defense tank") { it.jump(SkyBlockHud.stats[Stat.HEALTH.ordinal], Looks.FRAME) }
            if (feature == Feature.SCOREBOARD) SkyBlockHud.board?.let { board ->
                for (section in Section.entries) if (section.widgetPlace.isEmpty()) add("${board.label} > Sections", section.title) { it.jump(board, Looks.SECTIONS, section.name) }
                add("${board.label} > Sections > Purse", "Show changes (+20)", "coin gains purse") { it.jump(board, Looks.SECTIONS, Section.PURSE.name) }
            }
        }
        add("Tapestry settings", "Colors", "recolor palette theme replace color everywhere") { it.settings(SettingsTab.LOOK) }
        add("Tapestry settings", "Profiles", "layout ready look preset minimal glass classic") { it.settings(SettingsTab.PROFILES) }
        add("Tapestry settings", "Share or import", "code zip friend") { it.settings(SettingsTab.PROFILES) }
        add("Tapestry settings", "Turn off Tapestry") { it.settings(SettingsTab.GENERAL) }
        for (title in listOf("Twitch channel", "Twitch bots and commands", "Twitch message sound", "7TV emotes", "Shared chat")) add("Twitch chat", title) { it.toggle(EditorWindow.TWITCH) }
        add("Hidden messages", "Hide chat messages", "filter block ignore regex") { it.toggle(EditorWindow.HIDDEN_MESSAGES) }
        add("Tapestry settings", "Keybinds", "hotkey shortcut peek toggle scoreboard") { it.toggle(EditorWindow.KEYBINDS) }
        for (action in SpotifyAction.entries) add("Keybinds > Spotify", action.title) { it.toggle(EditorWindow.KEYBINDS) }
        return results
    }

    fun NodeBuilder.results(panel: EditorPanel, found: List<Result>) {
        if (found.isEmpty()) return
        heading("Settings")
        for ((index, result) in found.withIndex()) button(className = "result", key = "result-$index", title = "Open this setting", onClick = { result.open(panel) }) {
            span(className = "result-title") { +result.title }
            span(className = "result-place") { +result.place }
        }
    }
}
