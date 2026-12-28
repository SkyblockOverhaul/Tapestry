package net.sbo.tapestry.editor.features

import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.EditorWindow
import net.sbo.tapestry.editor.iconButton
import net.sbo.tapestry.editor.switch
import net.sbo.tapestry.element.free.CustomFrames
import net.sbo.tapestry.element.free.CustomTexts
import net.sbo.tapestry.element.free.FreeElements
import net.sbo.tapestry.skyblock.tablist.TabWidgets
import net.sbo.tapestry.twitch.TwitchChat
import net.sbo.tapestry.twitch.TwitchPlace
import net.sbo.tapestry.vanilla.chat.hide.ChatHider
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.select

private const val TWITCH = "Twitch chat"
private const val HIDER = "Hidden messages"
private const val FRAME = "Frame"
private const val TEXT = "Text"
private const val WIDGET = "Tab widget"

/**
 * The Features tab: everything Tapestry can do with one switch each. Returns the number of rows, so the panel knows whether a search found
 * something.
 */
internal fun NodeBuilder.featureList(screen: HudEditorScreen, panel: EditorPanel, search: String): Int {
    var count = 0
    for (group in Feature.Group.entries) {
        val features = Feature.entries.filter { it.group == group && (search.isEmpty() || it.matches(search)) }
        if (features.isEmpty()) continue
        heading(group.title)
        for (feature in features) feature(screen, panel, feature)
        count += features.size
    }
    val more = listOf(
        TWITCH to "Your stream chat in the chat or in an own frame",
        HIDER to if (screen.settings.customChat) "Shift + right click a chat line to hide it" else "Leave out chat messages you do not want to see",
        TEXT to "Your own words with values like purse, location or ping",
        FRAME to "A free box behind other elements",
        WIDGET to "One line of the player list as an own element"
    ).filter { (title, detail) -> search.isEmpty() || title.contains(search, true) || detail.contains(search, true) }
    if (more.isEmpty()) return count
    heading("More")
    for ((title, detail) in more) when (title) {
        TWITCH -> twitch(screen, panel, detail)
        HIDER -> row(title, detail, ChatHider.active, { panel.toggle(EditorWindow.HIDDEN_MESSAGES) }) {
            iconButton("settings", "Which messages are hidden") { panel.toggle(EditorWindow.HIDDEN_MESSAGES) }
        }
        FRAME -> row(title, detail, false, null) {
            button(className = "feature-add", title = "Add a free frame", onClick = { add(screen, panel, CustomFrames) }) { +"Add" }
        }
        TEXT -> row(title, detail, false, null) {
            button(className = "feature-add", title = "Add a free text", onClick = { add(screen, panel, CustomTexts) }) { +"Add" }
        }
        else -> row(title, detail, false, null) {
            val active = screen.settings.tabWidgets
            select(value = null, placeholder = "Add", className = "widget-select feature-select", onChange = { event ->
                screen.configure(screen.settings.copy(tabWidgets = screen.settings.tabWidgets + event.value, vanilla = true))
                TabWidgets.elements.lastOrNull()?.let { panel.options(it) }
            }) {
                for (section in TabWidgets.choices) option(section.name, section.title, disabled = section.name in active)
            }
        }
    }
    return count + more.size
}

private fun add(screen: HudEditorScreen, panel: EditorPanel, kind: FreeElements) {
    val id = kind.nextId(screen.settings)
    screen.configure(kind.with(screen.settings, kind.ids(screen.settings) + id).copy(vanilla = true))
    kind.elements.firstOrNull { it.id == id }?.let { panel.options(it) }
}

private fun NodeBuilder.feature(screen: HudEditorScreen, panel: EditorPanel, feature: Feature) {
    val on = feature.on(screen.settings)
    fun set(value: Boolean) {
        if (panel.menu.target.let { it != null && it === feature.target }) panel.options(null)
        screen.configure(feature.switch(screen.settings, value))
    }
    fun edit() {
        feature.target?.let { panel.options(it) }
    }
    row(feature.title, feature.detail, on, {
        if (!on) set(true)
        edit()
    }) {
        if (on) iconButton("settings", "Look and settings of ${feature.title}") { edit() }
        switch(on, turn(feature.title, on)) { set(!on) }
    }
}

private fun NodeBuilder.twitch(screen: HudEditorScreen, panel: EditorPanel, detail: String) {
    val settings = TwitchChat.settings
    val on = settings.place != TwitchPlace.OFF
    row(TWITCH, if (on) TwitchChat.status else detail, on, { panel.toggle(EditorWindow.TWITCH) }) {
        iconButton("settings", "Channel and where it shows") { panel.toggle(EditorWindow.TWITCH) }
        if (on || settings.channel.isNotEmpty()) switch(on, turn(TWITCH, on)) {
            screen.twitch(settings.copy(place = if (on) TwitchPlace.OFF else TwitchPlace.FRAME))
        }
    }
}

internal fun NodeBuilder.heading(title: String) {
    div(className = "feature-group") { +title }
}

private fun NodeBuilder.row(title: String, detail: String, on: Boolean, open: (() -> Unit)?, controls: NodeBuilder.() -> Unit) {
    div(className = "feature" + if (on) " on" else "", key = "feature-$title") {
        div(className = "feature-copy" + if (open != null) " open" else "", onClick = { open?.invoke() }) {
            div(className = "feature-title") { +title }
            div(className = "feature-detail") { +detail }
        }
        controls()
    }
}

private fun turn(title: String, on: Boolean) = if (on) "Turn $title off" else "Turn $title on"
