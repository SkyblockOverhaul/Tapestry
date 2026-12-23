package net.sbo.tapestry.vanilla.chat

import net.minecraft.ChatFormatting
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.mixin.ChatComponentAccessor
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import java.util.Optional

/**
 * Decides how a message goes on display: repeated ones join into one with a counter and a search leaves out the others.
 * Both only shape the wrapped lines Minecraft derives from its history. The history keeps every message as it arrived,
 * so listeners, logs and other mods never see a difference and a new wrap brings everything back.
 */
internal object ChatHistory {
    private val logger = System.getLogger("Tapestry")

    /** A message on display. [shown] is what Minecraft wrapped, [original] what the server sent last. */
    private class Entry(val original: GuiMessage, val shown: GuiMessage, val count: Int)

    /** By text, the message that came last at the end. It never holds more than what is on display. */
    private val entries = LinkedHashMap<String, Entry>()

    /** The search text in lower case, empty while nothing is searched. */
    var query = ""
        private set

    /** Messages the last search found. */
    var matches = 0
        private set

    /** True while a removed line took the view to the bottom, see [remove]. */
    private var overshot = false

    /** Shows only messages with [text]. Minecraft wraps its whole history again for it. */
    fun search(chat: ChatComponent, text: String) {
        val next = text.trim().lowercase()
        if (next == query) return
        query = next
        matches = 0
        chat.rescaleChat()
    }

    /**
     * The message to wrap in place of [message], or null to leave it out. This runs while Minecraft handles a chat packet,
     * where an error would close the connection. So on any error the message just shows as it came.
     */
    @JvmStatic
    fun display(chat: ChatComponent, message: GuiMessage): GuiMessage? = try {
        shape(chat, message)
    } catch (error: RuntimeException) {
        entries.clear()
        logger.log(System.Logger.Level.ERROR, "A chat message could not be joined or searched, it shows unchanged", error)
        message
    }

    private fun shape(chat: ChatComponent, message: GuiMessage): GuiMessage? {
        val stacking = ChatLook.stacking()
        val text = if (stacking || query.isNotEmpty()) plain(message) else return message
        if (query.isNotEmpty()) {
            if ((chat as ChatComponentAccessor).`tapestry$lines`().isEmpty()) matches = 0
            if (!text.lowercase().contains(query)) return null
            matches++
        }
        return if (stacking) stack(chat, message, text.trim()) else message
    }

    /** Runs after Minecraft added the lines of a message. */
    @JvmStatic
    fun settle(chat: ChatComponent) {
        if (!overshot) return
        overshot = false
        chat.scrollChat(-1)
    }

    /**
     * Joins [message] with the same one on display, however long ago that was. Blank lines and separators always stay.
     * The same text with another click target is another message, like two auctions, so both stay reachable.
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
        text.visit(FormattedText.StyledContentConsumer<Unit> { style, _ ->
            style.clickEvent?.let { if (found.lastOrNull() != it) found += it }
            Optional.empty()
        }, Style.EMPTY)
        return found
    }

    /**
     * Takes the lines of [shown] off the display. The view stays in place when they lay below it. At the very bottom Minecraft
     * would follow new messages again, so the view stops one line above it until the new lines are in, see [settle].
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

    private fun counted(message: GuiMessage, count: Int) = GuiMessage(
        message.addedTime(), Component.empty().append(message.content()).append(Component.literal(" (${count}x)").withStyle(ChatFormatting.GRAY)),
        message.signature(), message.source(), message.tag()
    )

    /** The message a wrapped line belongs to, without a counter. */
    fun messageOf(chat: ChatComponent, line: FormattedCharSequence): GuiMessage? {
        val shown = (chat as ChatComponentAccessor).`tapestry$lines`().firstOrNull { it.content() === line }?.parent() ?: return null
        return entries.values.firstOrNull { it.shown === shown }?.original ?: shown
    }

    /** All wrapped lines of the message [line] belongs to. */
    fun linesOf(chat: ChatComponent, line: FormattedCharSequence): List<FormattedCharSequence> {
        val lines = (chat as ChatComponentAccessor).`tapestry$lines`()
        val shown = lines.firstOrNull { it.content() === line }?.parent() ?: return emptyList()
        return lines.filter { it.parent() === shown }.map { it.content() }
    }

    fun plain(message: GuiMessage) = LineFormat.stripFormatting(message.content().string)
}
