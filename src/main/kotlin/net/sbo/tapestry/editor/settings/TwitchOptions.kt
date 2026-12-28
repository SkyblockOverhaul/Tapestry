package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.EditorWindow
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.twitch.TwitchChat
import net.sbo.tapestry.twitch.TwitchPlace
import net.sbo.tapestry.twitch.TwitchSettings
import net.sbo.tapestry.twitch.frame.TwitchFrame
import net.sbo.tapestry.twitch.message.TwitchParser
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.input

internal fun NodeBuilder.twitchWindow(screen: HudEditorScreen, panel: EditorPanel, close: () -> Unit) {
    settingsWindow("Twitch chat", close) { twitchOptions(screen, panel) }
}

/**
 * The Twitch settings. They are stored apart from the layout, see [TwitchSettings].
 * Only the channel input is a component. WeaveUI skips a component with equal props, so the status line would not follow there.
 */
private fun NodeBuilder.twitchOptions(screen: HudEditorScreen, panel: EditorPanel) {
    val settings = TwitchChat.settings
    div(className = "help-section") {
        setting("Channel", "Your Twitch name or link. Tapestry only reads the chat, so there is no login.") {
            channelInput(screen)
        }
        setting("Show messages", "In chat they look like [Twitch] Name: message. The own frame moves and styles like every element.") {
            div(className = "menu-chips") {
                place(screen, TwitchPlace.OFF, "Off", "Disconnect from Twitch")
                place(screen, TwitchPlace.CHAT, "In chat", "Between the normal Minecraft messages")
                place(screen, TwitchPlace.FRAME, "Own frame", "A separate Twitch chat on the HUD")
            }
        }
        setting("Include", "What else shows besides normal messages.") {
            div(className = "menu-chips chips-wrap") {
                include(screen, "Subs and raids", settings.events) { it.copy(events = !it.events) }
                include(screen, "Commands", settings.commands) { it.copy(commands = !it.commands) }
                include(screen, "Bots", settings.bots) { it.copy(bots = !it.bots) }
                include(screen, "7TV emotes", settings.sevenTv) { it.copy(sevenTv = !it.sevenTv) }
                include(screen, "Shared chat", settings.shared) { it.copy(shared = !it.shared) }
            }
        }
        twitchSound(screen)
        div(className = "twitch-status") { +TwitchChat.status }
        TwitchFrame.element?.let { frame ->
            button(className = "profile-new", onClick = {
                panel.toggle(EditorWindow.TWITCH)
                panel.options(frame)
            }) { +"Change the look of the frame" }
        }
    }
}

private fun NodeBuilder.place(screen: HudEditorScreen, place: TwitchPlace, title: String, hint: String) {
    chip(title, TwitchChat.settings.place == place, hint) { screen.twitch(TwitchChat.settings.copy(place = place)) }
}

private fun NodeBuilder.include(screen: HudEditorScreen, title: String, on: Boolean, change: (TwitchSettings) -> TwitchSettings) {
    chip(title, on, (if (on) "Hide " else "Show ") + title.lowercase()) { screen.twitch(change(TwitchChat.settings)) }
}

private val channelInput = component<HudEditorScreen>("TwitchChannel") { screen ->
    var text by useState(TwitchChat.settings.channel)
    var applied by useState(TwitchChat.settings.channel)
    val name = TwitchParser.channel(text)

    fun connect() {
        if (name == null) return
        val settings = TwitchChat.settings
        text = name
        applied = name
        screen.twitch(settings.copy(channel = name, place = if (settings.place == TwitchPlace.OFF) TwitchPlace.CHAT else settings.place))
    }
    div(className = "profile-actions") {
        input(className = "search twitch-channel", value = text, placeholder = "Twitch name", maxLength = 80,
            onInput = { text = it.value }, onKeyDown = { if (it.key == "Enter") connect() })
        button(className = "help-close", disabled = name == null || name == applied,
            title = if (name == null) "Enter a Twitch name" else "Read the chat of $name", onClick = { connect() }) { +"Connect" }
    }
}
