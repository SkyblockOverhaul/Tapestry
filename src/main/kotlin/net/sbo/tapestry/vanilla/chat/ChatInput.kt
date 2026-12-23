package net.sbo.tapestry.vanilla.chat

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.mixin.EditBoxAccessor
import net.sbo.tapestry.skyblock.tablist.ServerPalette
import net.sbo.tapestry.skyblock.tablist.TextPart
import net.sbo.tapestry.textures.FontLibrary
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span
import net.sbo.weaveui.core.layout.TextStyle
import net.sbo.weaveui.fabric.WeaveUIHud
import net.sbo.weaveui.fabric.font.FontManager
import kotlin.math.roundToInt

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
    private val STYLES = listOf("tapestry:skyblock.css")

    /** The input box of the open chat screen while it has the custom look. */
    var chat: EditBox? = null
    private val chatField = Field("Message")
    private val searchField = Field("Search")
    private var frame: WeaveUIHud? = null
    private var frameKey: Any? = null
    private var style: TextStyle? = null
    private var styleRevision = -1
    private var styleScale = 0
    private val widths = HashMap<Int, Float>()

    @JvmStatic
    fun owns(box: EditBox) = box === chat && ChatLook.inputLook() || box === ChatSearch.box

    private fun value(prop: StyleProp) = ChatLook.value(ChatLook.INPUT, prop)

    private fun style(): TextStyle {
        val current = style
        val scale = Minecraft.getInstance().window.guiScale
        if (current != null && styleRevision == ChatLook.revision && styleScale == scale) return current
        styleScale = scale
        widths.clear()
        styleRevision = ChatLook.revision
        val font = value(StyleProp.FONT)
        val family = when {
            font == null || font == "inter" -> "inter"
            font == "minecraft" -> "minecraft"
            FontLibrary.exists(font) -> FontLibrary.family(font)
            else -> "inter"
        }
        return TextStyle(listOf(family), size().toFloat(), 400, false, -1).also { style = it }
    }

    private fun size() = (value(StyleProp.SIZE)?.toIntOrNull() ?: 8).coerceIn(StyleProp.SIZE.min, ChatLook.MAX_SIZE)

    private fun advance(code: Int): Float {
        val current = style()
        if (widths.size > CACHE) widths.clear()
        return widths.getOrPut(code) { FontManager.width(String(Character.toChars(code)), current) }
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

    /** The longest start of [text] within [limit] px, or its longest end. */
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

    /** Draws the bar behind the input in place of the plain vanilla one. */
    fun bar(ctx: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int) {
        val key = listOf(ChatLook.revision, ChatLook.opens, width, height)
        val document = frame ?: WeaveUIHud(STYLES).also { frame = it }
        if (frameKey != key) {
            frameKey = key
            document.render {
                div(className = "chat-input " + ChatLook.openClass(), key = "${ChatLook.revision}/${ChatLook.opens}",
                    style = ChatLook.css(ChatLook.INPUT) + "width: ${width}px; height: ${height}px;")
            }
        }
        document.draw(ctx, x.toFloat(), y.toFloat())
    }

    @JvmStatic
    fun draw(box: EditBox, ctx: GuiGraphicsExtractor) {
        val searching = ChatSearch.box != null
        if (box === chat) chatField.draw(box, ctx, !searching) else searchField.draw(box, ctx, true)
    }

    fun drawSearch(box: EditBox, ctx: GuiGraphicsExtractor) = searchField.draw(box, ctx, true)

    fun release() {
        frame?.unmount()
        frame = null
        frameKey = null
        chat = null
        chatField.release()
        searchField.release()
    }

    /** The text of one input box as a cached document. It is built again only when the visible text or its colors change. */
    private class Field(private val hint: String) {
        private var document: WeaveUIHud? = null
        private var runs: List<Pair<String, String>>? = null
        private var revision = -1
        private var state = 0
        private var changedAt = 0L

        fun draw(box: EditBox, ctx: GuiGraphicsExtractor, active: Boolean) {
            val access = box as EditBoxAccessor
            val value = box.value
            val from = access.`tapestry$displayPos`().coerceIn(0, value.length)
            val visible = fit(value.substring(from), box.innerWidth, false)
            val next = parts(access, visible, from, value.length == from + visible.length && box.cursorPosition == value.length)
            val hud = document ?: WeaveUIHud(STYLES).also { document = it }
            if (runs != next || revision != ChatLook.revision) {
                runs = next
                revision = ChatLook.revision
                hud.render {
                    div(className = "chat-input-text", key = revision, style = ChatLook.textCss(ChatLook.INPUT) + "font-size: ${size()}px; height: ${HEIGHT}px;") {
                        div { for ((text, css) in next) span(style = css) { +text } }
                    }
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
            val now = System.currentTimeMillis()
            val current = 31 * value.hashCode() + box.cursorPosition
            if (current != state) {
                state = current
                changedAt = now
            }
            if (!active || cursor !in 0..visible.length || (now - changedAt) % BLINK_MS >= BLINK_MS / 2) return
            val at = x + exact(visible.substring(0, cursor)).roundToInt()
            ctx.fill(at, top + 2, at + 1, top + HEIGHT - 2, CURSOR)
        }

        /** The visible text with the colors Minecraft gives commands, then its gray suggestion or the hint. */
        private fun parts(access: EditBoxAccessor, visible: String, from: Int, atEnd: Boolean): List<Pair<String, String>> {
            if (visible.isEmpty()) return listOf(hint to "color: #7a7f88;")
            val result = ChatLine.read(access.`tapestry$format`(visible, from)).mapTo(ArrayList()) { run ->
                val style = run.style
                run.text to TextPart(run.text, style.color?.let { ServerPalette.of(it.value and 0xFFFFFF) }, style.isBold, style.isItalic, style.isUnderlined).css(null)
            }
            val suggestion = access.`tapestry$suggestion`()
            if (atEnd && !suggestion.isNullOrEmpty()) result += suggestion to "color: #7a7f88;"
            return result
        }

        fun release() {
            document?.unmount()
            document = null
            runs = null
        }
    }

    /** Right edge of the chat panel on the screen, so the input can end below it. */
    fun panelRight(): Int {
        val options = Minecraft.getInstance().options
        val scale = options.chatScale().get().toFloat().coerceAtLeast(0.1f)
        val width = net.minecraft.client.gui.components.ChatComponent.getWidth(options.chatWidth().get())
        return ((kotlin.math.ceil(width / scale) + 12) * scale).roundToInt()
    }
}
