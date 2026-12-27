package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.library.SoundLibrary
import net.sbo.tapestry.sound.SoundHandler
import net.sbo.tapestry.twitch.TwitchChat
import net.sbo.tapestry.twitch.TwitchSettings
import net.sbo.tapestry.twitch.TwitchSound
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.select
import net.sbo.weaveui.core.dsl.slider
import net.sbo.weaveui.core.dsl.span

private data class SoundProps(val screen: HudEditorScreen, val settings: TwitchSettings, val files: List<String>, val notice: String?)

internal fun NodeBuilder.twitchSound(screen: HudEditorScreen) {
    val settings = TwitchChat.settings
    setting("Message sound", "Plays for every new message except your own.") {
        div(className = "menu-chips") {
            for (on in listOf(false, true)) chip(if (on) "On" else "Off", settings.sound == on) { listen(screen, settings.copy(sound = on)) }
        }
    }
    if (settings.sound) soundControls(SoundProps(screen, settings, SoundLibrary.files, SoundLibrary.notice))
}

private fun listen(screen: HudEditorScreen, settings: TwitchSettings) {
    screen.twitch(settings)
    if (settings.sound) TwitchSound.preview(settings)
}

private val soundControls = component<SoundProps>("TwitchSound") { props ->
    val settings = props.settings
    var volume by useState(settings.volume)

    setting("Sound", "Import your own file or drop it on the editor. MP3, OGG and WAV work.") {
        div(className = "profile-actions") {
            select(value = settings.soundFile, className = "widget-select twitch-sound",
                onChange = { listen(props.screen, settings.copy(soundFile = it.value)) }) {
                for (file in props.files) option(file, if (file == SoundHandler.DEFAULT_SOUND) "Soft pluck" else file.substringBeforeLast('.'), title = file)
                if (settings.soundFile !in props.files) option(settings.soundFile, "Missing file", title = settings.soundFile)
            }
            button(className = "help-close", title = "Choose a sound file from your computer", onClick = { SoundLibrary.pick { props.screen.soundsAdded(it) } }) { +"Import" }
            chip("Folder", hint = "Open the sounds folder") { SoundHandler.openSoundFolder() }
        }
    }
    setting("Volume", "Does not depend on the volume of Minecraft.") {
        div(className = "profile-actions") {
            slider(value = volume, min = 0, max = 100, step = 5, className = "twitch-volume", onChange = { volume = it },
                onChangeEnd = { listen(props.screen, settings.copy(volume = it)) })
            span(className = "twitch-percent") { +"$volume%" }
            chip("Play", hint = "Plays the sound once") { TwitchSound.preview(settings) }
        }
    }
    props.notice?.let { div(className = "image-hint warn") { +it } }
}
