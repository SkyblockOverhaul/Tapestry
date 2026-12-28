package net.sbo.tapestry.vanilla.chat

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.util.ARGB
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.element.free.LiveTexts
import net.sbo.tapestry.vanilla.chat.ChatContent.runs
import net.sbo.tapestry.vanilla.chat.line.ChatSink
import net.sbo.tapestry.vanilla.chat.line.ShownRows
import net.sbo.weaveui.core.dsl.div

/**
 * What the chat draws above its cached document: lines a host moves many times per second and runs in fonts only Minecraft knows. The document
 * keeps their place free.
 */
internal class ChatOverlay {
    private val live = LiveTexts()

    /** Asks the host how its lines look right now. A line that still slides in stands still until it arrived. */
    fun animate(sink: ChatSink, ticks: Int, openedAt: Int) {
        val host = Tapestry.host ?: return
        val opening = ticks - openedAt in 0 until ChatStyle.ENTER_TICKS
        for (i in 0 until sink.count) {
            val line = sink.rows[i].line ?: continue
            line.animate(if (opening || ticks - line.enteredAt in 0 until ChatStyle.ENTER_TICKS) null else host.animatedText(line.source))
        }
    }

    /**
     * Draws the lines a host moves. The chat below keeps their place with an invisible copy, which also carries the clicks.
     * @param top Upper edge of the chat panel in the current pose.
     * @param scale The scale the current pose already has.
     */
    fun moving(ctx: GuiGraphicsExtractor, shown: ShownRows, top: Float, scale: Float) {
        val rows = shown.rows
        live.begin()
        if (rows.any { it.line?.live != null }) {
            val style = ChatStyle.lineCss()
            val smooth = ChatStyle.smooth()
            val shadow = ChatStyle.shadow()
            for (i in rows.indices) {
                val line = rows[i].line ?: continue
                val text = line.live ?: continue
                val place = shown.texts[i].current?.getBoundingClientRect() ?: continue
                val alpha = ChatContent.percent(rows[i].alpha)
                live.draw(ctx, place.x - ChatStyle.PAD, top + place.y, 1f, scale, text, listOf(ChatStyle.revision, ChatStyle.phase, alpha, line)) {
                    div(className = "chat chat-live", style = style + "opacity: $alpha;", key = ChatStyle.revision) {
                        val center = if (line.centered) "width: ${line.width}px; text-align: center;" else ""
                        div(className = "chat-text", style = center) { runs(line, line.liveRuns, smooth, shadow) }
                    }
                }
            }
        }
        live.end()
    }

    /** Draws the runs in a font only Minecraft knows. They have to be measured before, see [ShownRows.measure]. */
    fun natives(ctx: GuiGraphicsExtractor, shown: ShownRows) {
        val font = Minecraft.getInstance().font
        val shadow = ChatStyle.shadow()
        for (row in shown.rows) {
            val runs = row.line?.runs ?: continue
            for (i in runs.indices) {
                val run = runs[i]
                if (!run.native) continue
                val pose = ctx.pose()
                pose.pushMatrix()
                pose.translate(run.x, row.textY.toFloat())
                ctx.text(font, run.sequence, 0, 0, ARGB.white(row.alpha), shadow)
                pose.popMatrix()
            }
        }
    }

    fun release() = live.release()
}
