package net.sbo.tapestry.twitch.frame

import java.nio.ByteBuffer
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.multiplayer.chat.GuiMessageTag
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MessageSignature
import net.sbo.tapestry.mixin.chat.ChatComponentAccessor
import net.sbo.tapestry.twitch.TwitchGuests
import net.sbo.tapestry.twitch.message.TwitchMessage
import net.sbo.tapestry.vanilla.chat.ChatHistory

/**
 * Twitch messages in the Minecraft chat as `[Twitch] Name: message`. They go in through the normal method of the chat, so other chat mods
 * treat them like every line. They never pass the packet listeners that read what the server says. Every line carries an own signature. It
 * finds the line again when a moderator removes the message.
 */
internal object TwitchLines {
    const val PURPLE = 0xA970FF
    private const val GRAY = 0xA7ABB2
    private const val WHITE = 0xFFFFFF
    private const val CYAN = 0x4FD0E0
    private const val REMEMBERED = 200
    private const val SIGNATURE = 256

    private val tag = GuiMessageTag(0xFF000000.toInt() or PURPLE, null, null, "Twitch")

    private class Line(val signature: MessageSignature, val id: String, val userId: String)

    private val lines = ArrayDeque<Line>()
    private var serial = 0L

    fun add(chat: ChatComponent, message: TwitchMessage) {
        val signature = signature()
        val text = Component.literal("[Twitch] ").withColor(PURPLE)
        message.guest?.let { text.append(Component.literal("[" + (TwitchGuests.of(it)?.name ?: TwitchGuests.UNKNOWN) + "] ").withColor(CYAN)) }
        val content = when {
            message.event -> text.append(Component.literal(message.text).withColor(PURPLE))
            message.action -> text.append(Component.literal(message.name + " " + message.text).withColor(message.color))
            else -> text.append(Component.literal(message.name).withColor(message.color))
                .append(Component.literal(": " + message.text).withColor(WHITE))
        }
        lines += Line(signature, message.id, message.userId)
        if (lines.size > REMEMBERED) lines.removeFirst()
        chat.addPlayerMessage(content, signature, tag)
    }

    fun note(chat: ChatComponent, text: String) =
        chat.addPlayerMessage(Component.literal("[Twitch] ").withColor(PURPLE).append(Component.literal(text).withColor(GRAY)), null, tag)

    /**
     * Takes the lines of the removed messages out of the chat. Only lines this object added are ever touched.
     * The display loses just those lines. Only when one was joined with its repeats the chat wraps again to count anew.
     */
    fun remove(chat: ChatComponent, gone: (id: String, userId: String) -> Boolean) {
        val signatures = HashSet<MessageSignature>()
        lines.removeAll { line -> gone(line.id, line.userId).also { if (it) signatures += line.signature } }
        if (signatures.isEmpty()) return
        val access = chat as ChatComponentAccessor
        var joined = false
        access.`tapestry$messages`().removeIf { message ->
            val own = message.signature()?.let { it in signatures } == true
            if (own && ChatHistory.forget(message)) joined = true
            own
        }
        val scroll = access.`tapestry$scroll`()
        val display = access.`tapestry$lines`()
        var below = 0
        for (i in display.indices.reversed()) {
            if (display[i].parent().signature()?.let { it in signatures } != true) continue
            display.removeAt(i)
            if (i < scroll) below++
        }
        if (joined) {
            chat.rescaleChat()
            chat.scrollChat(scroll - below)
        } else if (scroll > 0) chat.scrollChat(-below)
    }

    fun forget() = lines.clear()

    private fun signature() = MessageSignature(ByteBuffer.allocate(SIGNATURE).put("tapestry-twitch".toByteArray()).putLong(++serial).array())
}
