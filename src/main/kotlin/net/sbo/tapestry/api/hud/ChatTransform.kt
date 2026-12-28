package net.sbo.tapestry.api.hud

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.VanillaLayer

/**
 * Applies the place of the chat in the layout to the open chat screen, which draws separately from the Fabric HUD. The custom input field has its own place.
 *
 * A host that draws at the messages asks [hidden], [scale], [x] and [y]. Everything returns the values of Minecraft while Tapestry is off
 * or the player is outside of SkyBlock. Use it on the client thread.
 */
object ChatTransform {
    /** The chat layer placed for the Chat context, or null when Minecraft draws the chat without changes. */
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

    /** Moves the pose to the place of the chat before the open chat draws its messages. Returns [HIDDEN], [ORIGINAL] or [PUSHED]. */
    @JvmStatic
    fun begin(ctx: GuiGraphicsExtractor): Int {
        val chat = current() ?: return ORIGINAL
        if (chat.hidden) return HIDDEN
        if (!chat.transformed) return ORIGINAL
        chat.push(ctx)
        return PUSHED
    }

    /**
     * Turns the mouse position in GUI pixels into the one Minecraft expects for its unmoved chat. It is [Int.MIN_VALUE] while the user hid
     * the chat, so nothing is hit.
     */
    @JvmStatic
    fun clickX(x: Int): Int = current()?.localX(x) ?: x

    @JvmStatic
    fun clickY(y: Int): Int = current()?.localY(y) ?: y

    val hidden get() = current()?.hidden == true
    val scale get() = current()?.scale ?: 1f

    /** Where a point of the unmoved chat lies on the screen, in GUI pixels. The opposite of [clickX]. */
    fun x(value: Float) = current()?.screenX(value) ?: value

    fun y(value: Float) = current()?.screenY(value) ?: value
}
