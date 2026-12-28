package net.sbo.tapestry.vanilla.chat.line

import java.util.function.Consumer
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.ChatComponent.ChatGraphicsAccess
import net.minecraft.client.multiplayer.chat.GuiMessageTag
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.vanilla.chat.ChatLook
import org.joml.Matrix3x2f

/**
 * Stands between the chat and its own sink for one drawing pass. Line backgrounds and texts are only remembered, [ChatLook] draws them
 * afterwards.
 * Minecraft still gets every text call with invisible text, so its hover state and whatever other mods attach there stay alive. Everything
 * else, like the scroll bar, goes through behind the new look.
 * One instance serves every frame, so a pass allocates nothing once its lists are grown.
 */
internal class ChatSink(private val find: (FormattedCharSequence) -> ChatLine) : ChatGraphicsAccess {
    private enum class Kind { FILL, TAG, ICON }

    /** A call of Minecraft that has to wait until the new line backgrounds are drawn. [a] to [d] are its places in order. */
    private class Call {
        var kind = Kind.FILL
        var a = 0
        var b = 0
        var c = 0
        var d = 0
        var color = 0
        var opacity = 0f
        var force = false
        var tag: GuiMessageTag? = null
        var icon: GuiMessageTag.Icon? = null
    }

    private var access: ChatGraphicsAccess? = null
    private var ctx: GuiGraphicsExtractor? = null
    val rows = ArrayList<ChatRow>()

    /** Line backgrounds in this pass. Minecraft draws all of them before the first text. */
    private var boxes = 0

    var count = 0
        private set

    var right = 0
        private set

    /** The pose right after Minecraft applied the chat scale. Other mods may have popped it again when the pass ends. */
    val pose = Matrix3x2f()
    private val later = ArrayList<Call>()
    private var calls = 0
    val busy get() = access != null

    fun start(ctx: GuiGraphicsExtractor, access: ChatGraphicsAccess) {
        this.ctx = ctx
        this.access = access
        boxes = 0
        count = 0
        calls = 0
        pose.set(ctx.pose())
    }

    fun stop() {
        access = null
        ctx = null
        for (i in 0 until calls) {
            later[i].tag = null
            later[i].icon = null
        }
    }

    override fun updatePose(consumer: Consumer<Matrix3x2f>) {
        access?.updatePose(consumer)
        ctx?.let { pose.set(it.pose()) }
    }

    /** Line backgrounds become rows. Everything drawn after the texts waits for [replay]. */
    override fun fill(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
        if (x0 == LINE_LEFT && count == 0) {
            if (rows.size == boxes) rows += ChatRow()
            val row = rows[boxes++]
            row.top = y0
            row.bottom = y1
            right = x1
            return
        }
        if (x0 == NOTE_LEFT && count == 0) {
            access?.fill(x0, y0, x1, y1, color)
            return
        }
        val call = call(Kind.FILL)
        call.a = x0
        call.b = y0
        call.c = x1
        call.d = y1
        call.color = color
    }

    /** Remembers the text and gives Minecraft an invisible one in its place, see [ChatLine.hit]. */
    override fun handleMessage(textY: Int, opacity: Float, text: FormattedCharSequence): Boolean {
        val target = access ?: return false
        if (count >= boxes) return target.handleMessage(textY, opacity, text)
        val row = rows[count++]
        val line = find(text)
        row.textY = textY
        row.alpha = opacity
        row.line = line
        return target.handleMessage(textY, 0f, line.hit)
    }

    override fun handleTag(x0: Int, y0: Int, x1: Int, y1: Int, opacity: Float, tag: GuiMessageTag) {
        val call = call(Kind.TAG)
        call.a = x0
        call.b = y0
        call.c = x1
        call.d = y1
        call.opacity = opacity
        call.tag = tag
    }

    override fun handleTagIcon(x: Int, y: Int, force: Boolean, tag: GuiMessageTag, icon: GuiMessageTag.Icon) {
        val call = call(Kind.ICON)
        call.a = x
        call.b = y
        call.force = force
        call.tag = tag
        call.icon = icon
    }

    private fun call(kind: Kind): Call {
        if (later.size == calls) later += Call()
        return later[calls++].also { it.kind = kind }
    }

    fun replay() {
        val target = access ?: return
        for (i in 0 until calls) {
            val call = later[i]
            when (call.kind) {
                Kind.FILL -> target.fill(call.a, call.b, call.c, call.d, call.color)
                Kind.TAG -> target.handleTag(call.a, call.b, call.c, call.d, call.opacity, call.tag ?: continue)
                Kind.ICON -> target.handleTagIcon(call.a, call.b, call.force, call.tag ?: continue, call.icon ?: continue)
            }
        }
    }

    private companion object {
        /** Only the backgrounds of lines start here. The scroll bar lies right of the text. */
        const val LINE_LEFT = -4

        /** Notes like the message queue. Their text goes straight to Minecraft, so their background has to come first. */
        const val NOTE_LEFT = -2
    }
}
