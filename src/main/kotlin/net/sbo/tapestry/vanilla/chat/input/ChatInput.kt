package net.sbo.tapestry.vanilla.chat.input

import kotlin.math.ceil
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.KeyedDocument
import net.sbo.tapestry.library.FontLibrary
import net.sbo.tapestry.mixin.chat.EditBoxAccessor
import net.sbo.tapestry.skyblock.tablist.content.TextPart
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.vanilla.chat.ChatLook
import net.sbo.tapestry.vanilla.chat.ChatStyle
import net.sbo.tapestry.vanilla.chat.line.ChatLine
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span
import net.sbo.weaveui.core.layout.TextStyle
import net.sbo.weaveui.fabric.font.FontManager
import net.sbo.weaveui.fabric.font.VanillaFont

/**
 * The look of the chat input and the search field. Minecraft keeps doing all the editing on its own input box.
 * This only draws the visible text, the selection and the cursor, and answers how wide a text is in the chosen font.
 */
internal object ChatInput {
    /** Moves the vanilla drawing out of sight. It still runs, so the mouse cursor and input methods keep working. */
    const val AWAY = -10_000f

    const val HEIGHT = 12
    private const val BLINK_MS = 1000L
    private const val SELECTION = 0x992f6fd6.toInt()
    private const val CURSOR = 0xffdbdee1.toInt()
    private const val CACHE = 512
    const val GRAY = "color: #7a7f88;"
    var chat: EditBox? = null
    private val chatField = Field("Message")
    private val searchField = Field("Search")
    private val frame = KeyedDocument()
    private var style: TextStyle? = null
    private var styleRevision = -1
    private var styleScale = 0
    private var styleFonts = -1
    private val widths = HashMap<Int, Float>()

    @JvmStatic
    fun owns(box: EditBox) = box === chat && ChatLook.inputLook() || box === ChatSearch.box

    /** Whether this box is the chat input at its own place, see [ChatInputPlace]. */
    private fun moves(box: EditBox) = box === chat && ChatLook.inputLook()

    @JvmStatic
    fun listBase(box: EditBox, original: Int, rows: Int) = if (moves(box)) ChatInputPlace.listBase(rows) else original

    @JvmStatic
    fun usageBase(box: EditBox, original: Int, rows: Int) = if (moves(box)) ChatInputPlace.usageBase(rows) else original

    private fun value(prop: StyleProp) = ChatStyle.value(ChatStyle.INPUT, prop)

    /** Read again when the style, the GUI scale or a font changed. That also clears [widths]. */
    private fun style(): TextStyle {
        val current = style
        val scale = Minecraft.getInstance().window.guiScale
        if (current != null && styleRevision == ChatStyle.revision && styleScale == scale && styleFonts == FontManager.generation) return current
        styleScale = scale
        styleFonts = FontManager.generation
        widths.clear()
        styleRevision = ChatStyle.revision
        val font = value(StyleProp.FONT)
        val family = when {
            font == null || font == "inter" -> "inter"
            font == "minecraft" -> "minecraft"
            FontLibrary.exists(font) -> FontLibrary.family(font)
            else -> "inter"
        }
        return TextStyle(listOf(family), ChatStyle.size(ChatStyle.INPUT).toFloat(), 400, false, -1).also { style = it }
    }

    /** Minecraft rounds the width of a text up. For single letters that adds up, so they are measured without it. */
    private fun advance(code: Int): Float {
        val current = style()
        if (widths.size > CACHE) widths.clear()
        return widths.getOrPut(code) {
            val text = String(Character.toChars(code))
            if (FontManager.fontFor(current) != null) FontManager.width(text, current)
            else Minecraft.getInstance().font.splitter.stringWidth(text) * current.fontSize / VanillaFont.NATIVE_SIZE
        }
    }

    private fun exact(text: String): Float {
        var width = 0f
        var i = 0
        while (i < text.length) {
            val code = text.codePointAt(i)
            width += advance(code)
            i += Character.charCount(code)
        }
        return width
    }

    @JvmStatic
    fun width(text: String) = exact(text).roundToInt()

    /** The longest start of a text that fits into [limit] GUI pixels, or its longest end when [end] is set. */
    @JvmStatic
    fun fit(text: String, limit: Int, end: Boolean): String {
        var width = 0f
        if (end) {
            var i = text.length
            while (i > 0) {
                val code = text.codePointBefore(i)
                width += advance(code)
                if (width > limit) break
                i -= Character.charCount(code)
            }
            return text.substring(i)
        }
        var i = 0
        while (i < text.length) {
            val code = text.codePointAt(i)
            width += advance(code)
            if (width > limit) break
            i += Character.charCount(code)
        }
        return text.substring(0, i)
    }

    fun bar(ctx: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int) {
        val key = listOf(ChatStyle.revision, ChatStyle.phase, ChatLook.opens, width, height)
        val document = frame.get(key) {
            div(className = "chat-input " + ChatStyle.openClass(), key = "${ChatStyle.revision}/${ChatLook.opens}",
                style = ChatStyle.css(ChatStyle.INPUT) + "width: ${width}px; height: ${height}px;")
        }
        ChatStyle.inputEffects.around(ctx, x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat(), 1f) {
            document.draw(ctx, x.toFloat(), y.toFloat())
        }
    }

    /** The cursor of the chat input hides while the search field is open. */
    @JvmStatic
    fun draw(box: EditBox, ctx: GuiGraphicsExtractor) {
        val searching = ChatSearch.box != null
        if (box === chat) chatField.draw(box, ctx, !searching) else searchField.draw(box, ctx, true)
    }

    fun drawSearch(box: EditBox, ctx: GuiGraphicsExtractor) = searchField.draw(box, ctx, true)

    /** Right edge of the chat panel on the screen, so the input can end below it. */
    fun panelRight(): Int {
        val scale = Minecraft.getInstance().options.chatScale().get().toFloat().coerceAtLeast(0.1f)
        return ((ceil(ChatLook.width() / scale) + 12) * scale).roundToInt()
    }

    fun release() {
        frame.release()
        chat = null
        chatField.release()
        searchField.release()
    }

    /** The text of one input box as a cached document. [hint] is the gray text of an empty box. */
    private class Field(private val hint: String) {
        private val document = KeyedDocument()

        /** Stands for the text and the cursor position. A change makes the cursor visible again for half a blink. */
        private var state = 0
        private var changedAt = 0L

        fun draw(box: EditBox, ctx: GuiGraphicsExtractor, active: Boolean) {
            val access = box as EditBoxAccessor
            val value = box.value
            val from = access.`tapestry$displayPos`().coerceIn(0, value.length)
            val visible = fit(value.substring(from), box.innerWidth, false)
            val next = parts(access, visible, from, value.length == from + visible.length && box.cursorPosition == value.length)
            val revision = ChatStyle.revision
            val hud = document.get(next to revision) {
                div(className = "chat-input-text", key = revision, style = ChatStyle.textCss(ChatStyle.INPUT) + "font-size: ${ChatStyle.size(ChatStyle.INPUT)}px; height: ${HEIGHT}px;") {
                    div { for ((text, css) in next) span(style = css) { +text } }
                }
            }
            val x = access.`tapestry$textX`()
            val top = access.`tapestry$textY`() - 2
            val cursor = box.cursorPosition - from
            val mark = (access.`tapestry$highlightPos`() - from).coerceIn(0, visible.length)
            if (cursor.coerceIn(0, visible.length) != mark) {
                val a = exact(visible.substring(0, minOf(mark, cursor.coerceIn(0, visible.length))))
                val b = exact(visible.substring(0, maxOf(mark, cursor.coerceIn(0, visible.length))))
                ctx.fill(x + a.roundToInt(), top + 1, x + b.roundToInt(), top + HEIGHT - 1, SELECTION)
            }
            hud.draw(ctx, x.toFloat(), top.toFloat())
            val now = GameClock.now()
            val current = 31 * value.hashCode() + box.cursorPosition
            if (current != state) {
                state = current
                changedAt = now
            }
            if (!active || cursor !in 0..visible.length || (now - changedAt) % BLINK_MS >= BLINK_MS / 2) return
            val at = x + exact(visible.substring(0, cursor)).roundToInt()
            ctx.fill(at, top + 2, at + 1, top + HEIGHT - 2, CURSOR)
        }

        /**
         * The visible text with the colors Minecraft gives commands as pairs of text and CSS, then its gray suggestion or the hint.
         * @param from Where [visible] starts in the whole text.
         * @param atEnd True when the cursor stands at the end, because only there Minecraft suggests something.
         */
        private fun parts(access: EditBoxAccessor, visible: String, from: Int, atEnd: Boolean): List<Pair<String, String>> {
            if (visible.isEmpty()) return listOf(hint to GRAY)
            val result = ChatLine.read(access.`tapestry$format`(visible, from)).mapTo(ArrayList()) { it.text to TextPart.of(it.text, it.style).css(null) }
            val suggestion = access.`tapestry$suggestion`()
            if (atEnd && !suggestion.isNullOrEmpty()) result += suggestion to GRAY
            return result
        }

        fun release() = document.release()
    }
}
