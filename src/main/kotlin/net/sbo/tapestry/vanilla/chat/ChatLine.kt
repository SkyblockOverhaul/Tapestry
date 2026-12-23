package net.sbo.tapestry.vanilla.chat

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.FontDescription
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref
import kotlin.math.roundToInt

/** Characters of one style. A run in another Minecraft font, like a logo font, is [native] and drawn by Minecraft. */
internal class ChatRun(val style: Style, val text: String) {
    val native = style.font != FontDescription.DEFAULT
    val sequence: FormattedCharSequence by lazy { FormattedCharSequence.forward(text, style) }
    val node = Ref<Element?>(null)

    /** Place inside the row after the layout. */
    var x = 0f
}

/**
 * One wrapped chat line of Minecraft, prepared once. Leading spaces become a margin of the same width as in Minecraft.
 * Many of them mean the server centered the text by hand, so the text centers in its old place whatever the font.
 */
internal class ChatLine(val source: FormattedCharSequence) {
    var runs = read(source)
        private set
    private val indent = runs.takeWhile { it.text.isBlank() }.sumOf { it.text.length } +
        (runs.firstOrNull { it.text.isNotBlank() }?.text?.let { text -> text.length - text.trimStart(' ').length } ?: 0)
    private val plain = runs.joinToString("") { it.text }
    val text = plain.trim()
    val margin = indent * SPACE

    /** Width of the text without its margin, as Minecraft draws it. */
    val width = (Minecraft.getInstance().font.width(source) - margin).coerceAtLeast(0)
    val centered = indent >= CENTERED

    /** The text style of a line that only separates, like a row of dashes. Null for normal lines. */
    val rule = if (isRule(text)) runs.first { it.text.isNotBlank() }.style else null

    /**
     * What Minecraft gets in place of the text: thin bars with the same click and hover events at the width of the new font.
     * They arrive with zero opacity, which Minecraft never draws but still checks for the mouse. So clicks, tooltips and insertions
     * keep working through the vanilla code. Spaces would not do, a text without visible glyphs has no area. Empty until the first layout.
     */
    var hit: FormattedCharSequence = FormattedCharSequence.EMPTY
        private set
    var measured = false
        private set

    /** The tick this line arrived, for its short animation. */
    var enteredAt = Int.MIN_VALUE / 2

    /** Changes with every new look of the same text. */
    var revision = 0
        private set
    private var live: FormattedCharSequence? = null

    init {
        runs = withoutIndent(runs)
    }

    /** Takes over the current colors of an animated line. The text itself never changes. */
    fun recolor(next: FormattedCharSequence) {
        if (next === live) return
        live = next
        runs = withoutIndent(read(next))
        measured = false
        revision++
    }

    /** Reads the places of all runs from the layout. [row] is the element they lie in. */
    fun measure(row: Element) {
        val origin = row.getBoundingClientRect().x
        val bar = Minecraft.getInstance().font.width(BAR).coerceAtLeast(1)
        val spans = ArrayList<Pair<Style, Int>>()
        var drawn = 0
        for (run in runs) {
            val rect = run.node.current?.getBoundingClientRect() ?: continue
            run.x = rect.x - origin
            val start = (run.x / bar).roundToInt()
            val end = ((run.x + rect.width) / bar).roundToInt()
            if (start > drawn) spans += Style.EMPTY to start - drawn
            if (end > maxOf(start, drawn)) spans += events(run.style) to end - maxOf(start, drawn)
            drawn = maxOf(drawn, end)
        }
        hit = if (spans.all { it.first == Style.EMPTY }) FormattedCharSequence.EMPTY else bars(spans)
        measured = true
    }

    private fun withoutIndent(all: List<ChatRun>): List<ChatRun> {
        if (indent == 0) return all
        var left = indent
        val result = ArrayList<ChatRun>(all.size)
        for (run in all) {
            if (left >= run.text.length) left -= run.text.length
            else {
                result += if (left == 0) run else ChatRun(run.style, run.text.substring(left))
                left = 0
            }
        }
        return result
    }

    companion object {
        /** Width of a space in the Minecraft font. */
        const val SPACE = 4
        private const val BAR = "|"
        private const val CENTERED = 6
        private const val RULE_LENGTH = 20
        private const val RULE_CHARS = "-_=~—─━═▬"

        fun isRule(text: String) = text.length >= RULE_LENGTH && text[0] in RULE_CHARS && text.all { it == text[0] }

        fun read(source: FormattedCharSequence): List<ChatRun> {
            val runs = ArrayList<ChatRun>()
            val text = StringBuilder()
            var last: Style? = null
            source.accept { _, style, code ->
                val current = last
                if (current != null && current != style) {
                    runs += ChatRun(current, text.toString())
                    text.clear()
                }
                last = style
                text.appendCodePoint(code)
                true
            }
            last?.let { if (text.isNotEmpty()) runs += ChatRun(it, text.toString()) }
            return runs
        }

        private fun events(style: Style): Style =
            Style.EMPTY.withClickEvent(style.clickEvent).withHoverEvent(style.hoverEvent).withInsertion(style.insertion)

        private fun bars(spans: List<Pair<Style, Int>>) = FormattedCharSequence { sink ->
            var index = 0
            for ((style, count) in spans) repeat(count) {
                if (!sink.accept(index++, style, BAR[0].code)) return@FormattedCharSequence false
            }
            true
        }
    }
}
