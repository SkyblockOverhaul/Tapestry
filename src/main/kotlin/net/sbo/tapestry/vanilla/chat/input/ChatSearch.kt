package net.sbo.tapestry.vanilla.chat.input

import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.screens.ChatHideScreen
import net.sbo.tapestry.element.KeyedDocument
import net.sbo.tapestry.mixin.chat.ChatScreenAccessor
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.vanilla.chat.ChatHistory
import net.sbo.tapestry.vanilla.chat.ChatLook
import net.sbo.tapestry.vanilla.chat.ChatStyle
import net.sbo.tapestry.vanilla.chat.hide.ChatHider
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.span

/**
 * The extras of the open chat: the search field, copying a message with a right click, hiding it with Shift and the width of the input.
 * Clicks another mod already used are left alone. The search field is no widget of the screen, so the chat input keeps its text, its focus and
 * everything mods do with it.
 */
internal object ChatSearch {
    private const val OPEN_WIDTH = 130
    const val BUTTON = 12
    const val GAP = 2
    private const val EDGE = 2

    /** The search starts this long after the last key, because each one wraps the whole history. */
    private const val DELAY_MS = 120L

    private const val COPIED_MS = 1000L
    private const val COPIED_WIDTH = 40
    private const val MAX_QUERY = 64

    var box: EditBox? = null
        private set
    private var screen: ChatScreen? = null
    private var typedAt = 0L
    private var copiedAt = 0L
    private val look = KeyedDocument()

    fun install() {
        ScreenEvents.AFTER_INIT.register { _, opened, width, height ->
            if (opened is ChatScreen && ChatLook.active()) open(opened, width, height)
        }
    }

    /** Also runs again for the same screen when the window size changes, then the search stays open. */
    private fun open(opened: ChatScreen, width: Int, height: Int) {
        if (screen !== opened) {
            screen = opened
            box = null
            ChatLook.opened()
        }
        ChatInput.chat = Screens.getWidgets(opened).firstNotNullOfOrNull { it as? EditBox }?.also { input ->
            if (ChatLook.inputLook()) {
                input.width = inputRight(width) - input.x - 4
                if (ChatInputPlace.move(input, height)) (opened as ChatScreenAccessor).`tapestry$suggestions`().updateCommandInfo()
                input.moveCursorTo(input.cursorPosition, false)
            }
        }
        box?.let(::place)
        ScreenKeyboardEvents.allowKeyPress(opened).register { _, event -> !key(event) }
        ScreenKeyboardEvents.allowCharType(opened).register { _, event ->
            val field = usable() ?: return@register true
            field.charTyped(event)
            false
        }
        ScreenMouseEvents.allowMouseClick(opened).register { _, event -> !click(event) }
        ScreenMouseEvents.afterMouseClick(opened).register { _, event, consumed -> consumed || hide(event) || copy(event) }
        //#if MC >= 26.4
        //$$ ScreenEvents.afterExtract(opened).register { _, ctx -> draw(ctx) }
        //#else
        ScreenEvents.afterExtract(opened).register { _, ctx, _, _, _ -> draw(ctx) }
        //#endif
        ScreenEvents.remove(opened).register { close(it) }
    }

    private fun close(closed: Screen) {
        if (screen !== closed) return
        leave()
        screen = null
        ChatInput.release()
        look.release()
    }

    private fun chat() = Minecraft.getInstance().gui.hud.chat

    fun enabled() = ChatLook.active() && ChatStyle.value(ChatStyle.EXTRAS, StyleProp.CHAT_SEARCH) != "false"

    private fun full() = ChatStyle.value(ChatStyle.INPUT, StyleProp.CHAT_INPUT_WIDTH) == "full"

    /** The edges of the input bar within [ChatInputPlace]. */
    fun inputLeft() = if (full()) EDGE else 0

    /** The width of the bar with the search button. A full one covers the screen with both margins. */
    fun span(width: Int) = if (full()) width else inputRight(width) + if (enabled()) GAP + BUTTON else 0

    /** Right edge of the input bar. The search button keeps its place beside it. */
    fun inputRight(width: Int): Int {
        val room = width - 2 - if (enabled()) BUTTON + GAP else 0
        return if (full()) room else minOf(ChatInput.panelRight(), room)
    }

    /** The input of Minecraft stays where it is, only the custom one can move. */
    private fun buttonLeft(width: Int) = inputRight(width) + GAP + if (ChatLook.inputLook()) ChatInputPlace.left else 0

    private fun fieldLeft(width: Int) = minOf(buttonLeft(width), width - 2 - OPEN_WIDTH)

    private fun top() = if (ChatLook.inputLook()) ChatInputPlace.top else Minecraft.getInstance().window.guiScaledHeight - 14

    private fun enter() {
        val font = Minecraft.getInstance().font
        box = EditBox(font, 0, 0, OPEN_WIDTH - 44, ChatInput.HEIGHT, Component.literal("Search the chat")).apply {
            setBordered(false)
            setMaxLength(MAX_QUERY)
            isFocused = true
            setResponder { typedAt = GameClock.now() }
        }.also(::place)
        typedAt = 0L
    }

    private fun place(field: EditBox) {
        field.x = fieldLeft(Minecraft.getInstance().window.guiScaledWidth) + 14
        field.y = top() + 2
    }

    private fun leave() {
        if (box == null) return
        box = null
        typedAt = 0L
        ChatHistory.search(chat(), "")
    }

    /** The open field, or null. It closes when the custom chat went off meanwhile, so it never takes keys unseen. */
    private fun usable(): EditBox? {
        if (box != null && !enabled()) leave()
        return box
    }

    /** Returns true when the key belongs to the search. An open field takes all of them, only the arrow and page keys go on to scroll the chat. */
    private fun key(event: KeyEvent): Boolean {
        if (event.key == InputConstants.KEY_F && (event.hasControlDown() || event.hasControlDownWithQuirk()) && enabled()) {
            if (box == null) enter() else leave()
            return true
        }
        val field = usable() ?: return false
        when {
            event.isEscape -> leave()
            event.isUp -> chat().scrollChat(1)
            event.isDown -> chat().scrollChat(-1)
            event.key == InputConstants.KEY_PAGEUP -> chat().scrollChat(chat().linesPerPage - 1)
            event.key == InputConstants.KEY_PAGEDOWN -> chat().scrollChat(1 - chat().linesPerPage)
            event.isConfirmation || event.isCycleFocus -> Unit
            else -> field.keyPressed(event)
        }
        return true
    }

    private fun click(event: MouseButtonEvent): Boolean {
        if (!enabled() || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false
        val width = Minecraft.getInstance().window.guiScaledWidth
        val y = event.y - top()
        if (y < 0 || y >= ChatInput.HEIGHT) return false
        val field = box
        val left = if (field == null) buttonLeft(width) else fieldLeft(width)
        val x = event.x - left
        if (x < 0 || x >= if (field == null) BUTTON else OPEN_WIDTH) return false
        if (field == null) enter()
        else if (x < BUTTON) leave()
        else field.onClick(event, false)
        return true
    }

    private fun hide(event: MouseButtonEvent): Boolean {
        if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT || !event.hasShiftDown() || !ChatLook.active()) return false
        val line = ChatLook.lineAt(event.x, event.y) ?: return false
        val text = ChatHider.suggest(ChatHistory.messageOf(chat(), line) ?: return false)
        if (text.isEmpty()) return false
        Minecraft.getInstance().gui.setScreen(ChatHideScreen(text, screen))
        return true
    }

    private fun copy(event: MouseButtonEvent): Boolean {
        if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT || !ChatLook.active() ||
            ChatStyle.value(ChatStyle.EXTRAS, StyleProp.CHAT_RIGHT_CLICK) == "off"
        ) return false
        val line = ChatLook.lineAt(event.x, event.y) ?: return false
        val message = ChatHistory.messageOf(chat(), line) ?: return false
        val text = ChatHistory.plain(message).trim()
        if (text.isEmpty()) return false
        Minecraft.getInstance().keyboardHandler.clipboard = text
        copiedAt = GameClock.now()
        ChatLook.flash(ChatHistory.linesOf(chat(), line))
        return true
    }

    private fun draw(ctx: GuiGraphicsExtractor) {
        val now = GameClock.now()
        if (typedAt != 0L && now - typedAt >= DELAY_MS) {
            typedAt = 0L
            box?.let { ChatHistory.search(chat(), it.value) }
        }
        val copied = copiedAt != 0L && now - copiedAt < COPIED_MS
        val field = box
        if (!copied && !enabled()) return
        val screenWidth = Minecraft.getInstance().window.guiScaledWidth
        val left = if (field == null) minOf(buttonLeft(screenWidth), screenWidth - 2 - if (copied) COPIED_WIDTH else BUTTON) else fieldLeft(screenWidth)
        val width = if (field != null) OPEN_WIDTH else if (copied) COPIED_WIDTH else BUTTON
        val count = if (field == null || ChatHistory.query.isEmpty()) "" else ChatHistory.matches.toString()
        val key = listOf(ChatStyle.revision, ChatStyle.phase, width, copied, count, ChatLook.opens)
        val document = look.get(key) {
            div(className = "chat-input chat-search " + ChatStyle.openClass(), key = "${ChatStyle.revision}/${ChatLook.opens}",
                style = ChatStyle.css(ChatStyle.INPUT) + "width: ${width}px; height: ${ChatInput.HEIGHT}px;") {
                if (field == null && copied) span(className = "chat-copied") { +"Copied" }
                else img("tapestry:icons/glyph/tracking.svg", className = "chat-search-icon")
                if (count.isNotEmpty()) span(className = "chat-search-count") { +count }
            }
        }
        ctx.nextStratum()
        document.draw(ctx, left.toFloat(), top().toFloat())
        if (field != null) ChatInput.drawSearch(field, ctx)
    }
}
