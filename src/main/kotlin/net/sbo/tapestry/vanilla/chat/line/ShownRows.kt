package net.sbo.tapestry.vanilla.chat.line

import kotlin.math.roundToInt
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.vanilla.chat.ChatLook
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref

/**
 * The rows the chat document was built from last. Each frame compares them with the rows Minecraft just placed, so [ChatLook] knows whether it
 * has to build again. A frame without a change allocates nothing here.
 */
internal class ShownRows {
    val rows = ArrayList<ChatRow>()
    private val revisions = ArrayList<Int>()
    val nodes = ArrayList<Ref<Element?>>()
    val texts = ArrayList<Ref<Element?>>()

    var right = 0
        private set
    private var built = false

    var flashed: List<FormattedCharSequence> = emptyList()
        private set
    private var flashUntil = 0L

    fun invalidate() {
        built = false
    }

    fun clear() {
        built = false
        rows.clear()
        revisions.clear()
    }

    fun flash(source: List<FormattedCharSequence>) {
        flashed = source
        flashUntil = GameClock.now() + FLASH_MS
        built = false
    }

    fun endFlash() {
        if (flashed.isNotEmpty() && GameClock.now() > flashUntil) {
            flashed = emptyList()
            built = false
        }
    }

    /** True for other rows, or for the same ones with another place, look or fading step. */
    fun changed(sink: ChatSink): Boolean {
        if (!built || rows.size != sink.count || right != sink.right) return true
        for (i in rows.indices) {
            val old = rows[i]
            val row = sink.rows[i]
            if (old.line !== row.line || old.top != row.top || old.bottom != row.bottom || step(old.alpha) != step(row.alpha) ||
                revisions[i] != row.line?.revision
            ) return true
        }
        return false
    }

    private fun step(alpha: Float) = (alpha * ALPHA_STEPS).roundToInt()

    /** Marks the lines that just arrived. They lie at the bottom and were not there in the last build. Call it before [remember]. */
    fun welcome(sink: ChatSink, ticks: Int) {
        if (rows.isEmpty()) return
        for (i in sink.count - 1 downTo 0) {
            val line = sink.rows[i].line ?: return
            if (rows.any { it.line?.source === line.source }) return
            line.enteredAt = ticks
        }
    }

    fun remember(sink: ChatSink) {
        built = true
        while (rows.size > sink.count) rows.removeLast()
        while (rows.size < sink.count) rows += ChatRow()
        revisions.clear()
        for (i in rows.indices) {
            val from = sink.rows[i]
            val to = rows[i]
            to.top = from.top
            to.bottom = from.bottom
            to.textY = from.textY
            to.alpha = from.alpha
            to.line = from.line
            revisions += from.line?.revision ?: 0
        }
        while (nodes.size < rows.size) {
            nodes += Ref<Element?>(null)
            texts += Ref<Element?>(null)
        }
        right = sink.right
    }

    /** Lets new lines read the places of their runs. The document has to be drawn once before. */
    fun measure() {
        for (i in rows.indices) {
            val line = rows[i].line ?: continue
            if (!line.measured) nodes[i].current?.let(line::measure)
        }
    }

    private companion object {
        const val ALPHA_STEPS = 16
        const val FLASH_MS = 700L
    }
}
