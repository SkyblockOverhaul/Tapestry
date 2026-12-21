package net.sbo.tapestry.api

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.VanillaLayer

/** Focused chat draws separately from the Fabric HUD. The input field stays in screen coordinates. */
object ChatTransform {
    private fun current(): VanillaLayer? {
        if (!Tapestry.enabled || !VanillaHud.inSkyBlock()) return null
        val chat = VanillaHud.chat
        val window = Minecraft.getInstance().window
        chat.resolve(HudContext.CHAT, window.guiScaledWidth, window.guiScaledHeight)
        return chat
    }

    const val HIDDEN = -1
    const val ORIGINAL = 0
    const val PUSHED = 1

    @JvmStatic
    fun begin(ctx: GuiGraphicsExtractor): Int {
        val chat = current() ?: return ORIGINAL
        if (chat.hidden) return HIDDEN
        if (!chat.transformed) return ORIGINAL
        chat.push(ctx)
        return PUSHED
    }

    @JvmStatic
    fun clickX(x: Int): Int = current()?.localX(x) ?: x

    @JvmStatic
    fun clickY(y: Int): Int = current()?.localY(y) ?: y

    val hidden get() = current()?.hidden == true
    val scale get() = current()?.scale ?: 1f
    fun x(value: Float) = current()?.screenX(value) ?: value
    fun y(value: Float) = current()?.screenY(value) ?: value
}
