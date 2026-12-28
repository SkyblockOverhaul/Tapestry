package net.sbo.tapestry.vanilla.chat

import net.minecraft.ChatFormatting
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.mixin.chat.ChatComponentAccessor
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.vanilla.chat.hide.ChatHider
import net.sbo.tapestry.vanilla.chat.line.ChatLine
import net.sbo.tapestry.vanilla.text.forEachStyled

/**
 * Joins repeated messages into one with a counter and leaves out what a search does not match or [ChatHider] hides.
 * Both only shape the wrapped lines Minecraft derives from its history. The history keeps every message as it arrived, so listeners, logs and
 * other mods never see a difference.
 */
internal object ChatHistory {

    private class Entry(val original: GuiMessage, val shown: GuiMessage, val count: Int)

    private val entries = LinkedHashMap<String, Entry>()

    var query = ""
        private set

    var matches = 0
        private set

    private var overshot = false

    /** Shows only messages that contain [text] in any case. Minecraft wraps its whole history again for it. */
    fun search(chat: ChatComponent, text: String) {
        val next = text.trim().lowercase()
        if (next == query) return
        query = next
        matches = 0
        chat.rescaleChat()
    }

    /**
     * Returns what Minecraft wraps for a message, or null to leave it out. A new wrap of the history runs through here too.
     * This runs while Minecraft handles a chat packet, where an error would close the connection. So on any error the message shows as it
     * came.
     */
    @JvmStatic
    fun display(chat: ChatComponent, message: GuiMessage): GuiMessage? = try {
        shape(chat, message)
    } catch (error: RuntimeException) {
        entries.clear()
        logger.error("A chat message could not be joined or searched, it shows unchanged", error)
        message
    }

    /** Searches first and joins repeats after it, so [matches] counts every message that was found. */
    private fun shape(chat: ChatComponent, message: GuiMessage): GuiMessage? {
        if (ChatHider.active && ChatHider.hides(message)) return null
        val stacking = ChatLook.stacking()
        val text = if (stacking || query.isNotEmpty()) plain(message) else return message
        if (query.isNotEmpty()) {
            if ((chat as ChatComponentAccessor).`tapestry$lines`().isEmpty()) matches = 0
            if (!text.lowercase().contains(query)) return null
            matches++
        }
        return if (stacking) stack(chat, message, text.trim()) else message
    }

    /** Ends the view correction of a joined message. Runs after Minecraft added the lines of a message. */
    @JvmStatic
    fun settle(chat: ChatComponent) {
        if (!overshot) return
        overshot = false
        chat.scrollChat(-1)
    }

    /**
     * Joins [message] with the same one on display, however long ago that was. Blank lines and separators always stay. The same text with
     * another click target is another message, like two auctions, so both stay reachable.
     */
    private fun stack(chat: ChatComponent, message: GuiMessage, key: String): GuiMessage {
        val lines = (chat as ChatComponentAccessor).`tapestry$lines`()
        if (lines.isEmpty()) entries.clear()
        if (key.isEmpty() || ChatLine.isRule(key)) return message
        val old = entries.remove(key)?.takeIf { sameClicks(it.original, message) && remove(chat, lines, it.shown) }
        val count = (old?.count ?: 0) + 1
        val shown = if (count == 1) message else counted(message, count)
        entries[key] = Entry(message, shown, count)
        while (entries.size > lines.size + 1) entries.remove(entries.keys.first())
        return shown
    }

    private fun sameClicks(a: GuiMessage, b: GuiMessage) = a.content() == b.content() || clicks(a.content()) == clicks(b.content())

    private fun clicks(text: Component): List<ClickEvent> {
        val found = ArrayList<ClickEvent>()
        text.forEachStyled { style, _ -> style.clickEvent?.let { if (found.lastOrNull() != it) found += it } }
        return found
    }

    /**
     * Takes the lines of [shown] off the display and keeps the view in place. At the very bottom Minecraft would follow new messages again, so
     * the view stops one line above it until the new lines are in, see [settle].
     * @param lines The display lines of Minecraft, newest first.
     * @return False when [shown] is no longer on display.
     */
    private fun remove(chat: ChatComponent, lines: MutableList<GuiMessage.Line>, shown: GuiMessage): Boolean {
        val first = lines.indexOfFirst { it.parent() === shown }
        if (first < 0) return false
        val scroll = (chat as ChatComponentAccessor).`tapestry$scroll`()
        var removed = 0
        while (first < lines.size && lines[first].parent() === shown) {
            lines.removeAt(first)
            removed++
        }
        if (scroll > first) {
            val back = minOf(removed, scroll - first)
            overshot = back == scroll
            chat.scrollChat(if (overshot) 1 - back else -back)
        }
        return true
    }

    /**
     * Lets go of a message that leaves the chat, so it no longer counts as a repeat.
     * @return True when its line stands for several messages. Then nothing is forgotten and only a new wrap helps.
     */
    fun forget(message: GuiMessage): Boolean {
        val key = plain(message).trim()
        val entry = entries[key] ?: return false
        if (entry.count > 1) return true
        entries.remove(key)
        return false
    }

    /** Adds a gray counter. The host hears about it, so its animated names go on. */
    private fun counted(message: GuiMessage, count: Int): GuiMessage {
        val counter = Component.literal(" (${count}x)").withStyle(ChatFormatting.GRAY)
        val shown = Component.empty().append(message.content()).append(counter)
        Tapestry.host?.repeated(message.content(), shown, counter)
        return GuiMessage(message.addedTime(), shown, message.signature(), message.source(), message.tag())
    }

    /** The original message of a wrapped line, without a counter. [line] is compared by reference. */
    fun messageOf(chat: ChatComponent, line: FormattedCharSequence): GuiMessage? {
        val shown = (chat as ChatComponentAccessor).`tapestry$lines`().firstOrNull { it.content() === line }?.parent() ?: return null
        return entries.values.firstOrNull { it.shown === shown }?.original ?: shown
    }

    /** All wrapped lines of the message [line] belongs to, newest first. */
    fun linesOf(chat: ChatComponent, line: FormattedCharSequence): List<FormattedCharSequence> {
        val lines = (chat as ChatComponentAccessor).`tapestry$lines`()
        val shown = lines.firstOrNull { it.content() === line }?.parent() ?: return emptyList()
        return lines.filter { it.parent() === shown }.map { it.content() }
    }

    fun plain(message: GuiMessage) = LineFormat.stripFormatting(message.content().string)
}
