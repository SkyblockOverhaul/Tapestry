package net.sbo.tapestry.editor.input

import java.nio.file.Path
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StyleKind
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.EditorWindow
import net.sbo.tapestry.editor.settings.SettingsTab
import net.sbo.tapestry.library.FontLibrary
import net.sbo.tapestry.library.LibraryFiles
import net.sbo.tapestry.library.SoundLibrary
import net.sbo.tapestry.library.TextureLibrary
import net.sbo.tapestry.sound.SoundHandler
import net.sbo.tapestry.twitch.TwitchChat
import net.sbo.tapestry.twitch.TwitchSound

/** Takes the files the user drops onto the editor and the images picked in the system dialog. */
internal class FileDrops(private val screen: HudEditorScreen, private val panel: EditorPanel) {
    var template: Path? = null
        private set

    /** Why the last fonts were refused, for the settings window. */
    var fontNotice: String? = null
        private set

    /**
     * Template archives open in the settings window. Font and sound files go to their folders, everything else to the texture folder. A
     * sound opens the Twitch window, because only the Twitch chat uses sounds. With an image picker open the first image is set on its
     * row.
     */
    fun dropped(paths: List<Path>) {
        val (archives, files) = paths.partition { it.fileName?.toString()?.endsWith(".zip", true) == true }
        if (archives.isNotEmpty()) {
            template = archives.first()
            panel.options(null)
            panel.listScroll.revealTemplate = true
            panel.settings(SettingsTab.PROFILES)
        }
        val (sounds, others) = files.partition { SoundHandler.supported(it.fileName?.toString().orEmpty()) }
        if (sounds.isNotEmpty()) {
            panel.show(EditorWindow.TWITCH)
            SoundLibrary.import(sounds, ::soundsAdded)
        }
        val (fonts, images) = others.partition { FontLibrary.supported(it.fileName?.toString().orEmpty()) }
        if (fonts.isNotEmpty()) FontLibrary.import(fonts) { _, refused -> fontsAdded(refused) }
        if (images.isNotEmpty()) TextureLibrary.import(images, ::imported)
    }

    private fun fontsAdded(refused: List<String>) {
        fontNotice = LibraryFiles.notice(refused)
        if (refused.isEmpty()) panel.changed() else panel.settings(SettingsTab.LOOK)
    }

    /** Runs on the client thread after an import. The first new sound becomes the message sound and plays once. */
    fun soundsAdded(added: List<String>) {
        val file = added.firstOrNull() ?: return panel.changed()
        val next = TwitchChat.settings.copy(sound = true, soundFile = file)
        screen.twitch(next)
        panel.changed()
        TwitchSound.preview(next)
    }

    /** Runs on the client thread after an import. Sets the first file on the open picker row and notes refused files. */
    fun imported(added: List<String>, refused: List<String>) {
        val window = panel.menu
        window.notice = LibraryFiles.notice(refused)
        val open = window.picker
        val target = window.target
        if (open != null && target != null && added.isNotEmpty()) {
            val prop = StyleProp.entries.firstOrNull { it.key == open.substringAfter('/') && it.kind == StyleKind.IMAGE }
            if (prop != null) screen.restyle(target, open.substringBefore('/'), prop, added.first(), true)
        }
        panel.changed()
    }
}
