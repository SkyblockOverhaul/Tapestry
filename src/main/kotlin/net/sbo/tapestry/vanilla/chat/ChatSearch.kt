package net.sbo.tapestry.vanilla.chat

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
import net.sbo.tapestry.api.StyleProp
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.span
import net.sbo.weaveui.fabric.WeaveUIHud

/**
 * The extras of the open chat: the search field, copying a message with a right click and the width of the input.
 * Everything hangs on the screen events of Fabric. Clicks another mod already used are left alone, and the search field is
 * no widget of the screen, so the chat input keeps its text, its focus and everything mods do with it.
 */
internal object ChatSearch {
    private const val OPEN_WIDTH = 130
    private const val BUTTON = 12
    private const val GAP = 2
    private const val DELAY_MS = 120L
    private const val COPIED_MS = 1000L
    private const val COPIED_WIDTH = 40
    private const val MAX_QUERY = 64
    private val STYLES = listOf("tapestry:skyblock.css")

    /** The search field while it is open. */
    var box: EditBox? = null
        private set
    private var screen: ChatScreen? = null
    private var typedAt = 0L
    private var copiedAt = 0L
    private var hud: WeaveUIHud? = null
    private var hudKey: Any? = null

    fun install() {
        ScreenEvents.AFTER_INIT.register { _, opened, width, height ->
            if (opened is ChatScreen && ChatLook.active()) open(opened, width, height)
        }
    }

    private fun open(opened: ChatScreen, width: Int, height: Int) {
        if (screen !== opened) {
            screen = opened
            box = null
            ChatLook.opened()
        }
        ChatInput.chat = Screens.getWidgets(opened).firstNotNullOfOrNull { it as? EditBox }?.also { input ->
            if (ChatLook.inputLook()) {
                input.width = inputRight(width) - input.x - 4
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
        ScreenMouseEvents.afterMouseClick(opened).register { _, event, consumed -> consumed || copy(event) }
        ScreenEvents.afterExtract(opened).register { _, ctx, _, _, _ -> draw(ctx) }
        ScreenEvents.remove(opened).register { close(it) }
    }

    private fun close(closed: Screen) {
        if (screen !== closed) return
        leave()
        screen = null
        ChatInput.release()
        hud?.unmount()
        hud = null
        hudKey = null
    }

    private fun chat() = Minecraft.getInstance().gui.hud.chat

    private fun enabled() = ChatLook.active() && ChatLook.value(ChatLook.EXTRAS, StyleProp.CHAT_SEARCH) != "false"

    /** Right edge of the input bar. The search button keeps its place beside it. */
    fun inputRight(width: Int): Int {
        val room = width - 2 - if (enabled()) BUTTON + GAP else 0
        return if (ChatLook.value(ChatLook.INPUT, StyleProp.CHAT_INPUT_WIDTH) == "full") room else minOf(ChatInput.panelRight(), room)
    }

    private fun fieldLeft(width: Int) = minOf(inputRight(width) + GAP, width - 2 - OPEN_WIDTH)

    private fun top() = Minecraft.getInstance().window.guiScaledHeight - 14

    private fun enter() {
        val font = Minecraft.getInstance().font
        box = EditBox(font, 0, 0, OPEN_WIDTH - 44, ChatInput.HEIGHT, Component.literal("Search the chat")).apply {
            setBordered(false)
            setMaxLength(MAX_QUERY)
            isFocused = true
            setResponder { typedAt = System.currentTimeMillis() }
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

    /** Returns true when the key belongs to the search. Without an open field only Ctrl + F does. */
    private fun key(event: KeyEvent): Boolean {
        if (event.key == InputConstants.KEY_F && event.hasControlDown() && enabled()) {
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
        val left = if (field == null) inputRight(width) + GAP else fieldLeft(width)
        val x = event.x - left
        if (x < 0 || x >= if (field == null) BUTTON else OPEN_WIDTH) return false
        if (field == null) enter()
        else if (x < BUTTON) leave()
        else field.onClick(event, false)
        return true
    }

    /** Copies the whole message below the mouse, however many lines it has. */
    private fun copy(event: MouseButtonEvent): Boolean {
        if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT || !ChatLook.active() ||
            ChatLook.value(ChatLook.EXTRAS, StyleProp.CHAT_RIGHT_CLICK) == "off"
        ) return false
        val line = ChatLook.lineAt(event.x, event.y) ?: return false
        val message = ChatHistory.messageOf(chat(), line) ?: return false
        val text = ChatHistory.plain(message).trim()
        if (text.isEmpty()) return false
        Minecraft.getInstance().keyboardHandler.clipboard = text
        copiedAt = System.currentTimeMillis()
        ChatLook.flash(ChatHistory.linesOf(chat(), line))
        return true
    }

    private fun draw(ctx: GuiGraphicsExtractor) {
        val now = System.currentTimeMillis()
        if (typedAt != 0L && now - typedAt >= DELAY_MS) {
            typedAt = 0L
            box?.let { ChatHistory.search(chat(), it.value) }
        }
        val copied = now - copiedAt < COPIED_MS
        val field = box
        if (!copied && !enabled()) return
        val screenWidth = Minecraft.getInstance().window.guiScaledWidth
        val left = if (field == null) minOf(inputRight(screenWidth) + GAP, screenWidth - 2 - if (copied) COPIED_WIDTH else BUTTON) else fieldLeft(screenWidth)
        val width = if (field != null) OPEN_WIDTH else if (copied) COPIED_WIDTH else BUTTON
        val count = if (field == null || ChatHistory.query.isEmpty()) "" else ChatHistory.matches.toString()
        val key = listOf(ChatLook.revision, width, copied, count, ChatLook.opens)
        val document = hud ?: WeaveUIHud(STYLES).also { hud = it }
        if (hudKey != key) {
            hudKey = key
            document.render {
                div(className = "chat-input chat-search " + ChatLook.openClass(), key = "${ChatLook.revision}/${ChatLook.opens}",
                    style = ChatLook.css(ChatLook.INPUT) + "width: ${width}px; height: ${ChatInput.HEIGHT}px;") {
                    if (field == null && copied) span(className = "chat-copied") { +"Copied" }
                    else img("tapestry:icons/glyph/tracking.svg", className = "chat-search-icon")
                    if (count.isNotEmpty()) span(className = "chat-search-count") { +count }
                }
            }
        }
        ctx.nextStratum()
        document.draw(ctx, left.toFloat(), top().toFloat())
        if (field != null) ChatInput.drawSearch(field, ctx)
    }
}
