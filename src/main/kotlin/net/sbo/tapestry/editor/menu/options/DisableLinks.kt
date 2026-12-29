package net.sbo.tapestry.editor.menu.options

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.EditorWindow
import net.sbo.tapestry.editor.move.detach
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.element.free.FreeElements
import net.sbo.tapestry.element.free.FreeLayers
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.tablist.TabWidgets
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.tapestry.style.HiddenColors
import net.sbo.tapestry.twitch.TwitchChat
import net.sbo.tapestry.twitch.TwitchPlace
import net.sbo.tapestry.twitch.frame.TwitchFrame
import net.sbo.tapestry.vanilla.LayerReplacement
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.VanillaLayer
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button

/**
 * The link at the end of a style tab that turns the element off or goes back to the version of Minecraft. Elements of the host and of
 * other mods have none. [open] shows the menu of another element, or closes it with null.
 */
internal fun NodeBuilder.disableLinks(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel, open: (EditorTarget?) -> Unit) {
    val kind = FreeLayers.kindOf(target)
    if (kind != null) deleteElement(screen, target, kind, open)
    else if (target === TwitchFrame.element) twitchLinks(screen, panel, open)
    else if (target === SpotifyHud.element) spotifyLinks(screen, panel, open)
    else if (TabWidgets.section(target) != null) {
        endLink("Remove widget", "Takes this widget off the HUD. Its look is kept") {
            val key = TabWidgets.section(target)?.name ?: return@endLink
            open(null)
            SkyBlockHud.save()
            screen.configure(screen.settings.copy(tabWidgets = screen.settings.tabWidgets - key))
        }
    } else if (target === SkyBlockHud.inventory || target === SkyBlockHud.armor || target === SkyBlockHud.equipment || target === SkyBlockHud.pet) {
        endLink("Disable HUD", "Takes this element off the HUD. Its place and look are kept") {
            val prefs = screen.settings
            open(null)
            SkyBlockHud.save()
            screen.configure(when (target) {
                SkyBlockHud.inventory -> prefs.copy(inventoryHud = false)
                SkyBlockHud.armor -> prefs.copy(armorHud = false)
                SkyBlockHud.equipment -> prefs.copy(equipmentHud = false)
                else -> prefs.copy(petHud = false)
            })
        }
    } else if (target is VanillaLayer && target.replacement != null) {
        val custom = target.replacement!!
        if (target !== VanillaHud.actionBar) vanillaLink(screen, target, custom, open)
    } else switchBack(screen, target, target === SkyBlockHud.board, open)
}

internal fun NodeBuilder.vanillaLink(screen: HudEditorScreen, target: EditorTarget, custom: LayerReplacement, open: (EditorTarget?) -> Unit) {
    endLink("Use vanilla " + target.label.lowercase(), "Goes back to the look of Minecraft. Your own look is kept") {
        screen.configure(custom.toggle(screen.settings, false))
        open(target)
    }
}

/** Turning off removes the frame and keeps its place and look for the next time. */
private fun NodeBuilder.twitchLinks(screen: HudEditorScreen, panel: EditorPanel, open: (EditorTarget?) -> Unit) {
    button(className = "menu-link", title = "Channel and which messages show", onClick = {
        panel.toggle(EditorWindow.TWITCH)
    }) { +"Channel settings" }
    endLink("Turn off", "Takes the Twitch chat off the HUD. Its place and look are kept") {
        open(null)
        screen.twitch(TwitchChat.settings.copy(place = TwitchPlace.OFF))
    }
}

private fun NodeBuilder.spotifyLinks(screen: HudEditorScreen, panel: EditorPanel, open: (EditorTarget?) -> Unit) {
    button(className = "menu-link", title = "Keys for pause, skip, volume and more", onClick = { panel.toggle(EditorWindow.KEYBINDS) }) { +"Keybinds" }
    endLink("Turn off", "Takes Spotify off the HUD. Its place and look are kept") {
        open(null)
        screen.configure(screen.settings.copy(spotifyHud = false))
    }
}

private fun NodeBuilder.switchBack(screen: HudEditorScreen, target: EditorTarget, board: Boolean, open: (EditorTarget?) -> Unit) {
    if (target !is WeaveUIElement) return
    endLink(if (board) "Use vanilla scoreboard" else "Use vanilla action bar", "Goes back to the look of the server. Your own look is kept") {
        val settings = screen.settings
        screen.configure(if (board) settings.copy(customScoreboard = false) else settings.copy(statBars = false))
        open(if (board) VanillaHud.scoreboard else VanillaHud.actionBar)
    }
}

private fun NodeBuilder.deleteElement(screen: HudEditorScreen, target: EditorTarget, kind: FreeElements, open: (EditorTarget?) -> Unit) {
    val id = target.editorId
    val armed = screen.menu.deleting == id
    button(className = "menu-link menu-end" + if (armed) " danger" else "", title = "Deletes this element with its place and look", onClick = {
        if (!armed) {
            screen.menu.deleting = id
            screen.refreshMenu()
        } else {
            screen.menu.deleting = null
            val settings = screen.settings
            open(null)
            screen.configure(kind.with(settings, kind.ids(settings) - id).copy(
                styles = settings.styles - id,
                hiddenColors = HiddenColors.filter(settings.hiddenColors) { it != id },
                areas = settings.areas - id,
                groups = settings.groups.mapValues { (_, groups) -> groups.detach(id) }
            ))
        }
    }) { +if (armed) "Click again to delete" else "Delete" }
}

private fun NodeBuilder.endLink(title: String, hint: String, action: () -> Unit) {
    button(className = "menu-link menu-end", title = hint, onClick = { action() }) { +title }
}
