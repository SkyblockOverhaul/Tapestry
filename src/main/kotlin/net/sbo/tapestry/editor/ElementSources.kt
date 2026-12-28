package net.sbo.tapestry.editor

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.element.free.FreeLayers
import net.sbo.tapestry.mods.ModTarget
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.tablist.TabWidgets
import net.sbo.tapestry.spotify.SpotifyHud
import net.sbo.tapestry.twitch.frame.TwitchFrame
import net.sbo.tapestry.vanilla.VanillaLayer
import net.sbo.tapestry.vanilla.chat.input.ChatInputPlace

/**
 * Tells which source of the panel an element belongs to. Minecraft layers and the elements of Tapestry follow the Vanilla source,
 * elements of a plugin follow their mod and everything else belongs to the host.
 */
internal object ElementSources {
    fun active(target: EditorTarget, settings: EditorSettings) =
        when (target) {
            is VanillaLayer, is WeaveUIElement, ChatInputPlace -> settings.vanilla
            is ModTarget -> target.spec.mod.id !in settings.hiddenMods && target.available(settings.context)
            else -> settings.sbo && target.available(settings.context)
        }

    fun disabled(focus: EditorTarget?, value: EditorSettings) = when (focus) {
        null -> false
        is VanillaLayer -> !value.vanilla
        ChatInputPlace -> !value.vanilla || !value.customChat
        is WeaveUIElement -> !value.vanilla || when {
            FreeLayers.kindOf(focus) != null -> FreeLayers.kindOf(focus)?.ids(value)?.contains(focus.id) != true
            focus === TwitchFrame.element -> false
            focus === SpotifyHud.element -> !value.spotifyHud
            focus === SkyBlockHud.board -> !value.customScoreboard
            focus === SkyBlockHud.inventory -> !value.inventoryHud
            focus === SkyBlockHud.armor -> !value.armorHud
            focus === SkyBlockHud.equipment -> !value.equipmentHud
            focus === SkyBlockHud.pet -> !value.petHud
            TabWidgets.section(focus) != null -> TabWidgets.section(focus)?.name !in value.tabWidgets
            else -> !value.statBars
        }
        is ModTarget -> focus.spec.mod.id in value.hiddenMods
        else -> !value.sbo
    }
}
