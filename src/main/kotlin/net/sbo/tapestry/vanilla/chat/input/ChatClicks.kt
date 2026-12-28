package net.sbo.tapestry.vanilla.chat.input

import java.util.function.Consumer
import net.minecraft.client.gui.components.ChatComponent.ChatGraphicsAccess
import net.minecraft.client.multiplayer.chat.GuiMessageTag
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.vanilla.chat.line.ChatLine
import org.joml.Matrix3x2f

/**
 * Stands between the chat and the sink of Minecraft that looks for the text below a click. Each line is swapped for its [ChatLine.hit], so a
 * click finds the text where the custom font drew it.
 */
internal class ChatClicks(private val find: (FormattedCharSequence) -> ChatLine?) : ChatGraphicsAccess {
    var access: ChatGraphicsAccess? = null

    override fun updatePose(consumer: Consumer<Matrix3x2f>) {
        access?.updatePose(consumer)
    }

    override fun fill(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
        access?.fill(x0, y0, x1, y1, color)
    }

    override fun handleMessage(textY: Int, opacity: Float, text: FormattedCharSequence) =
        access?.handleMessage(textY, opacity, find(text)?.takeIf { it.measured }?.hit ?: text) ?: false

    override fun handleTag(x0: Int, y0: Int, x1: Int, y1: Int, opacity: Float, tag: GuiMessageTag) {
        access?.handleTag(x0, y0, x1, y1, opacity, tag)
    }

    override fun handleTagIcon(x: Int, y: Int, force: Boolean, tag: GuiMessageTag, icon: GuiMessageTag.Icon) {
        access?.handleTagIcon(x, y, force, tag, icon)
    }
}
