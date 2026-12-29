package net.sbo.tapestry.element.free

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.skyblock.scoreboard.LineFormat
import net.sbo.tapestry.skyblock.text.LiveValues
import net.sbo.tapestry.skyblock.text.Placeholder
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.vanilla.VanillaHud

/**
 * Free texts of the user, with values like `{purse}`, colors like `&a` and `|` for a new line. The text is stored in the style of the element,
 * so undo, sharing and profiles work like for every other setting.
 */
internal object CustomTexts : FreeElements("tapestry:text-", "Text", 60, 14, Looks.text) {
    private const val EMPTY = "New text"
    private const val HOLD_MS = 10_000L
    private const val HOLD_CHARS = 3

    private val shown = HashMap<String, String>()
    private val live = HashSet<String>()
    private val holds = HashMap<String, Hold>()
    private var editing = false

    /** The longest recent text of an element. [width] is 0 until a shorter one follows. */
    private class Hold(val revision: Int, var length: Int) {
        var width = 0f
        var until = Long.MAX_VALUE

        fun grow(text: Int) {
            length = text
            width = 0f
            until = Long.MAX_VALUE
        }
    }

    override fun ids(settings: EditorSettings) = settings.texts
    override fun with(settings: EditorSettings, ids: List<String>) = settings.copy(texts = ids)

    private fun stored(element: WeaveUIElement) = element.look.value(Looks.TEXT, StyleProp.CUSTOM_TEXT).orEmpty()

    /**
     * Runs once per tick and builds a text only when it reads different. In the open [editor] an empty text shows a hint and missing
     * values show a sample. A text nobody sees, also outside SkyBlock, is not read, because the ping would send packets for it.
     */
    fun refresh(editor: Boolean) {
        val switched = editing != editor
        editing = editor
        val now = GameClock.now()
        val skyBlock = VanillaHud.inSkyBlock()
        for (i in elements.indices) {
            val element = elements[i]
            if (!editor && (!skyBlock || element.hidden || element.inactive) && !switched) continue
            val reads = element.id in live
            if ((switched || reads) && current(element) != shown[element.id]) build(element)
            else if (now >= holds[element.id]?.until ?: Long.MAX_VALUE) build(element)
        }
    }

    /** Without a value a line like `Gummy: {gummy}` can go away. The open editor always shows every line. */
    private fun wanted(element: WeaveUIElement): String {
        val text = stored(element)
        if (editing || element.look.value(Looks.TEXT, StyleProp.HIDE_ZERO) != "true") return text
        return text.split('|').filterNot(LiveValues::empty).joinToString("|")
    }

    private fun current(element: WeaveUIElement) = LiveValues.fill(wanted(element), editing)
        .let { text -> if (LineFormat.stripFormatting(text).isBlank()) if (editing) EMPTY else "" else text }

    /**
     * The least width in pixels. A number that loses a digit, like a ping between 98 and 102, would make the element jump with every
     * change. So it keeps its width for a while and shrinks only when the text stays short.
     */
    private fun heldWidth(element: WeaveUIElement, text: String): Float {
        val hold = holds[element.id]?.takeIf { it.revision == element.look.revision }
            ?: Hold(element.look.revision, text.length).also { holds[element.id] = it }
        val now = GameClock.now()
        if (editing || !element.present || text.length >= hold.length || hold.length - text.length > HOLD_CHARS || now >= hold.until) hold.grow(text.length)
        else if (hold.width == 0f) {
            hold.width = element.drawnWidth / element.scale
            hold.until = now + HOLD_MS
        }
        return hold.width
    }

    override fun build(element: WeaveUIElement) {
        val text = current(element)
        shown[element.id] = text
        if (Placeholder.isLive(stored(element))) live += element.id else live -= element.id
        if (text.isBlank()) return element.clear()
        val width = heldWidth(element, text)
        val frame = element.look.css(Looks.FRAME) + if (width > 0f && element.look.value(Looks.FRAME, StyleProp.FRAME_WIDTH) == null) "min-width: ${width}px;" else ""
        element.lines(text.split('|').map { it.trim() }, frame)
    }
}
