package net.sbo.tapestry.vanilla.chat

import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.ServerIcons.serverText
import net.sbo.tapestry.skyblock.tablist.ServerPalette
import net.sbo.tapestry.skyblock.tablist.content.TabContent
import net.sbo.tapestry.skyblock.tablist.content.TextPart
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.vanilla.chat.line.ChatLine
import net.sbo.tapestry.vanilla.chat.line.ChatRun
import net.sbo.tapestry.vanilla.chat.line.ShownRows
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

internal object ChatContent {
    /**
     * Every row keeps the height and the gap Minecraft gave it. The elements are stored back into [shown].
     * All empty messages of Minecraft are the same object, so their rows go by the place and not by the line.
     * @param own The name of the player. Lines with it get their own ground when the user chose a color for that.
     * @param ticks The current HUD tick. It decides which lines still count as arriving.
     */
    fun NodeBuilder.chat(shown: ShownRows, own: String, open: Boolean, ticks: Int) {
        val rows = shown.rows
        val frame = ChatStyle.frame()
        val panel = frame[StyleProp.CHAT_BOX.key] != "lines"
        val fit = frame[StyleProp.CHAT_FIT.key] == "true"
        val box = ChatStyle.css(Looks.FRAME)
        val smooth = ChatStyle.smooth()
        val shadow = ChatStyle.shadow()
        val mention = ChatStyle.mention()
        val width = if (fit) "" else "min-width: ${shown.right - ChatStyle.PAD}px;"
        div(className = "chat " + if (open) ChatStyle.openClass() else "", style = ChatStyle.lineCss(), key = "${ChatStyle.revision}/${ChatLook.opens}/$open") {
            if (panel) div(className = "chat-box", style = box + "opacity: " + percent(boxAlpha(shown)), key = "box")
            for (i in rows.indices) {
                val row = rows[i]
                val line = row.line ?: continue
                val gap = if (i == 0) 0 else (row.top - rows[i - 1].bottom).coerceAtLeast(0)
                div(className = "chat-row", key = if (line.source === FormattedCharSequence.EMPTY) i else line, ref = shown.nodes[i],
                    style = "height: ${row.bottom - row.top}px; margin-top: ${gap}px; opacity: ${percent(row.alpha)}; $width") {
                    if (!panel) div(className = "chat-box chat-line", style = box)
                    if (mention != null && TabContent.mentions(line.text, own)) div(className = "chat-box chat-line", style = "background-color: $mention;")
                    if (shown.flashed.any { it === line.source }) div(className = "chat-box chat-line chat-flash")
                    content(line, shown.texts[i], smooth, shadow, ticks)
                }
            }
        }
    }

    /** The background fades with the last visible line. The opacity of the options is for the text alone. */
    fun boxAlpha(shown: ShownRows): Float {
        val full = (Minecraft.getInstance().options.chatOpacity().get().toFloat() * 0.9f + 0.1f).coerceAtLeast(0.1f)
        return (shown.rows.maxOf { it.alpha } / full).coerceIn(0f, 1f)
    }

    /** A separator becomes a thin bar in its own color. A line that a host moves stays invisible here and only keeps its place, see [ChatOverlay]. */
    private fun NodeBuilder.content(line: ChatLine, node: Ref<Element?>, smooth: Boolean, shadow: Boolean, ticks: Int) {
        val rule = line.rule
        if (rule != null) {
            val color = rule.color?.let { "#%06x".format(ServerPalette.of(it.value and 0xFFFFFF)) } ?: "#ffffff"
            div(className = "chat-text", style = "margin-left: ${line.margin}px; width: ${line.width}px; height: 1px; background-color: $color;")
            return
        }
        val center = if (line.centered) " width: ${line.width}px; text-align: center;" else ""
        val entering = if (ticks - line.enteredAt in 0 until ChatStyle.ENTER_TICKS) " " + ChatStyle.openClass() else ""
        val hidden = if (line.live != null) " visibility: hidden;" else ""
        div(className = "chat-text$entering", style = "margin-left: ${line.margin}px;$center$hidden", ref = node) { runs(line, line.runs, smooth, shadow) }
    }

    /**
     * Adds the styled pieces of one line with the search hits marked. A run in a font only Minecraft knows leaves a gap of its exact width,
     * which [ChatOverlay] fills.
     * @param smooth True to draw the known icons of the server as SVG icons.
     */
    fun NodeBuilder.runs(line: ChatLine, runs: List<ChatRun>, smooth: Boolean, shadow: Boolean) {
        val found = marks(line)
        var at = 0
        for (run in runs) {
            val from = at
            at += run.text.length
            if (run.native) {
                val width = Minecraft.getInstance().font.width(run.sequence)
                span(className = "chat-gap", style = "width: ${width}px;", ref = run.node)
                continue
            }
            val style = run.style
            val part = TextPart.of(run.text, style)
            val drop = if (run.drop > 0) "vertical-align: -${run.drop}px;" else ""
            span(style = part.css(null) + drop, ref = run.node) {
                if (style.isObfuscated) +("§k" + run.text)
                else if (found.isEmpty()) serverText(run.text, smooth, shadow)
                else marked(run.text, from, found, smooth, shadow)
            }
        }
    }

    private fun marks(line: ChatLine): List<IntRange> {
        val query = ChatHistory.query
        if (query.isEmpty()) return emptyList()
        val text = line.runs.joinToString("") { it.text }.lowercase()
        return generateSequence(text.indexOf(query).takeIf { it >= 0 }) { last -> text.indexOf(query, last + query.length).takeIf { it >= 0 } }
            .map { it until it + query.length }.toList()
    }

    private fun NodeBuilder.marked(text: String, from: Int, found: List<IntRange>, smooth: Boolean, shadow: Boolean) {
        var i = 0
        while (i < text.length) {
            val inside = found.any { from + i in it }
            var end = i + 1
            while (end < text.length && found.any { from + end in it } == inside) end++
            val piece = text.substring(i, end)
            if (inside) span(className = "chat-mark") { serverText(piece, smooth, shadow) } else serverText(piece, smooth, shadow)
            i = end
        }
    }

    fun percent(value: Float) = (value.coerceIn(0f, 1f) * 100f).roundToInt().toString() + "%"
}
