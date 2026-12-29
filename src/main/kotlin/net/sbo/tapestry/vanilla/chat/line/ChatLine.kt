package net.sbo.tapestry.vanilla.chat.line

import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.library.font.GameFont
import net.sbo.weaveui.core.dom.Element

/**
 * One wrapped chat line of Minecraft, prepared once. All sizes are GUI pixels before the chat scale.
 * Leading spaces become a margin of the same width as in Minecraft. Many of them mean the server centered the text by hand, so the text
 * centers in its old place whatever the font.
 * @param limit The width Minecraft wrapped the line to. It wraps with another font than the server counts with, so the old place can end
 * outside of the chat.
 */
internal class ChatLine(val source: FormattedCharSequence, limit: Int = Int.MAX_VALUE) {
    var runs = read(source)
        private set

    private val indent = runs.takeWhile { it.text.isBlank() }.sumOf { it.text.length } +
        (runs.firstOrNull { it.text.isNotBlank() }?.text?.let { text -> text.length - text.trimStart(' ').length } ?: 0)
    private val content = runs.joinToString("") { it.text }
    val text = content.trim()
    private val place = indent * SPACE
    val width = (GameFont.packWidth(source) - place).coerceIn(0, limit)
    val margin = if (place + width <= limit) place else (limit - width) / 2
    val centered = indent >= CENTERED
    val rule = if (isRule(text)) runs.first { it.text.isNotBlank() }.style else null

    /**
     * What Minecraft gets in place of the text: thin bars with the same click and hover events at the width of the new font.
     * They arrive with zero opacity, which Minecraft never draws but still checks for the mouse. So clicks, tooltips and insertions keep
     * working through the vanilla code. Spaces would not do, a text without visible glyphs has no area.
     */
    var hit: FormattedCharSequence = FormattedCharSequence.EMPTY
        private set

    var measured = false
        private set

    var enteredAt = Int.MIN_VALUE / 2

    var revision = 0
        private set

    var live: FormattedCharSequence? = null
        private set

    var liveRuns: List<ChatRun> = emptyList()
        private set

    init {
        runs = withoutIndent(runs)
    }

    /** Takes over the current look of an animated line every frame. The same object as before means nothing moved. */
    fun animate(next: FormattedCharSequence?) {
        if (next === live) return
        val moving = next != null
        if (moving != (live != null)) revision++
        live = next
        liveRuns = if (next == null) emptyList() else withoutIndent(read(next))
    }

    /** Reads the places of all runs from the layout and builds [hit] from them. Runs once per line after its first draw. */
    fun measure(row: Element) {
        val origin = row.getBoundingClientRect().x
        val bar = Minecraft.getInstance().font.splitter.stringWidth(BAR_TEXT).coerceAtLeast(1f)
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
        const val SPACE = 4
        private const val BAR = "|"
        private val BAR_TEXT = FormattedCharSequence.forward(BAR, Style.EMPTY)

        private const val CENTERED = 6
        private const val RULE_LENGTH = 20
        private const val RULE_CHARS = "-_=~—─━═▬"

        fun isRule(text: String) = text.length >= RULE_LENGTH && text[0] in RULE_CHARS && text.all { it == text[0] }

        fun withoutRests(lines: List<FormattedCharSequence>): List<FormattedCharSequence> {
            var rule: Char? = null
            return lines.filter { line ->
                val text = plain(line)
                val last = rule
                val rest = last != null && text.startsWith(' ') && text.isNotBlank() && text.trim().all { it == last }
                if (!rest) rule = text.trim().takeIf(::isRule)?.first()
                !rest
            }
        }

        private fun plain(source: FormattedCharSequence) = buildString {
            source.accept { _, _, code ->
                appendCodePoint(code)
                true
            }
        }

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
