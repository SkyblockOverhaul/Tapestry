package net.sbo.tapestry.vanilla.text

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.mixin.hud.HudTextAccessor
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.vanilla.VanillaHud

/** The action bar text. While stat bars are on it only shows what they leave over, like vanilla does then. */
internal object ActionBarText : TextLayer(Component.literal("Action bar text")) {
    private const val FADE_TICKS = 20f

    override val layer get() = VanillaHud.actionBar

    override fun switched(settings: EditorSettings) = settings.customActionBar

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customActionBar = on)

    override fun read(mc: Minecraft, hud: HudTextAccessor): Component? {
        if (hud.`tapestry$actionBarTime`() <= 0) return null
        return SkyBlockHud.remainingText(hud.`tapestry$actionBar`())?.takeIf { it.string.isNotBlank() }
    }

    override fun alpha(hud: HudTextAccessor) = hud.`tapestry$actionBarTime`() / FADE_TICKS

    override fun offset(mc: Minecraft) = 72
}
