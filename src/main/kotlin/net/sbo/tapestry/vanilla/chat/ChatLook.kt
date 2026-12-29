package net.sbo.tapestry.vanilla.chat

import java.util.IdentityHashMap
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.gui.components.ChatComponent.ChatGraphicsAccess
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.io.logger
import net.sbo.tapestry.mixin.chat.ChatComponentAccessor
import net.sbo.tapestry.skyblock.tablist.ServerPalette
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.vanilla.LayerReplacement
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.chat.ChatContent.chat
import net.sbo.tapestry.vanilla.chat.hide.ChatHider
import net.sbo.tapestry.vanilla.chat.input.ChatClicks
import net.sbo.tapestry.vanilla.chat.input.ChatInput
import net.sbo.tapestry.vanilla.chat.input.ChatInputPlace
import net.sbo.tapestry.vanilla.chat.input.ChatSearch
import net.sbo.tapestry.vanilla.chat.line.ChatLine
import net.sbo.tapestry.vanilla.chat.line.ChatSink
import net.sbo.tapestry.vanilla.chat.line.ShownRows
import net.sbo.weaveui.fabric.WeaveUIHud
import org.joml.Matrix3x2f
import org.joml.Vector2f

/**
 * The custom look of the chat. It changes only how the lines Minecraft already placed are drawn, see [ChatSink]. Wrapping, line height,
 * scrolling, fading and clicks stay vanilla and no message is changed or kept here.
 * A drawing pass starts with [begin]. Then Minecraft draws into the sink and [finish] draws the result. The document is built again only when
 * a line, its place or its fading step changed, see [ShownRows].
 */
internal object ChatLook : LayerReplacement {
    /** Lines above this size would overlap, because the line height belongs to Minecraft. */
    const val MAX_SIZE = 10

    private const val MAX_LINES = 512

    /** What the chat needs beside its text. */
    private const val EDGE = 12
    override val parts get() = ChatStyle.parts

    override var enabled = false
        private set

    /** Set by an error while drawing. Vanilla draws the chat until the style changes or [release] runs. */
    private var broken = false
    private var hud: WeaveUIHud? = null
    private val lines = IdentityHashMap<FormattedCharSequence, ChatLine>()
    private val sink = ChatSink(::line)
    private val clicks = ChatClicks { lines[it] }
    private val shown = ShownRows()
    private val overlay = ChatOverlay()
    private var palette = -1
    private var guiScale = 0
    private var stacked = false
    private var hiding = false
    private var wide = ChatStyle.VANILLA_WIDTH

    var opens = 0
        private set
    private var openedAt = 0
    private var wasOpen = false
    private var lastScroll = 0
    private val place = Matrix3x2f()

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customChat = on)

    override fun configure(settings: EditorSettings) {
        enabled = settings.customChat
        if (ChatStyle.update(settings.styles[VanillaHud.chat.id].orEmpty())) {
            broken = false
            forget()
        }
        if (!enabled) release()
    }

    override fun release() {
        hud?.unmount()
        hud = null
        overlay.release()
        ChatInputPlace.clear()
        broken = false
        forget()
    }

    private fun forget() {
        lines.clear()
        shown.clear()
    }

    fun active() = enabled && !broken && Tapestry.enabled && VanillaHud.inUse()

    fun inputLook() = active() && ChatStyle.value(ChatStyle.INPUT, StyleProp.CHAT_INPUT) != "false"

    fun stacking() = active() && ChatStyle.value(ChatStyle.EXTRAS, StyleProp.CHAT_REPEATS) != "off"

    /**
     * Wraps the history again when stacking or hiding starts or ends or a wide chat changes, also through entering or leaving SkyBlock. Else old repeats stay apart and their
     * counters begin again. An open chat waits, because a new wrap scrolls it down.
     */
    fun follow(mc: Minecraft) {
        val now = stacking()
        val hides = ChatHider.active
        val width = width(ChatStyle.VANILLA_WIDTH)
        if (now == stacked && hides == hiding && width == wide || mc.level == null || mc.gui.screen() is ChatScreen) return
        stacked = now
        hiding = hides
        wide = width
        mc.gui.hud.chat.rescaleChat()
    }

    /** The width of the chat on the screen. Only an option of Minecraft at its maximum can become wider here. */
    @JvmStatic
    fun width(original: Int): Int {
        if (original < ChatStyle.VANILLA_WIDTH || !active()) return original
        return ChatStyle.width.coerceIn(ChatStyle.VANILLA_WIDTH, widest())
    }

    /** The width with the option of Minecraft as it is now. */
    fun width() = width(ChatComponent.getWidth(Minecraft.getInstance().options.chatWidth().get()))

    fun widest() = (Minecraft.getInstance().window.guiScaledWidth - EDGE).coerceIn(ChatStyle.VANILLA_WIDTH, StyleProp.CHAT_WIDTH.max)

    /** The rest of a separator that did not fit into one line would be a second, short one. */
    @JvmStatic
    fun wrapped(lines: List<FormattedCharSequence>) = if (active()) ChatLine.withoutRests(lines) else lines

    private fun textWidth() = (width() / Minecraft.getInstance().options.chatScale().get().coerceAtLeast(0.1)).toInt()

    /**
     * How many lines Minecraft keeps, never below [original]. It also holds outside SkyBlock and while a layout loads, else a visit to the
     * lobby would cut the history for good.
     */
    @JvmStatic
    fun limit(original: Int) = if (enabled && Tapestry.wanted) maxOf(original, ChatStyle.history) else original

    fun opened() {
        opens++
        openedAt = Minecraft.getInstance().gui.hud.guiTicks
        shown.invalidate()
    }

    /** Draws the custom input bar in place of the vanilla one with these edges, at its own place. Returns false when vanilla draws its own. */
    @JvmStatic
    fun bar(ctx: GuiGraphicsExtractor, x0: Int, y0: Int, x1: Int, y1: Int): Boolean {
        if (!inputLook() || ChatInput.chat == null || y1 - y0 != ChatInput.HEIGHT) return false
        val right = ChatSearch.inputRight(x1 + x0)
        val left = ChatSearch.inputLeft()
        ChatInputPlace.place()
        ChatInput.bar(ctx, ChatInputPlace.left + left, ChatInputPlace.top, right - left, y1 - y0)
        return true
    }

    fun lineAt(x: Double, y: Double): FormattedCharSequence? {
        val point = place.invert(Matrix3x2f()).transformPosition(Vector2f(x.toFloat(), y.toFloat()))
        if (point.x < -ChatStyle.PAD || point.x >= shown.right) return null
        return shown.rows.firstOrNull { point.y >= it.top && point.y < it.bottom }?.line?.source
    }

    fun flash(source: List<FormattedCharSequence>) = shown.flash(source)

    private fun line(text: FormattedCharSequence) = lines.getOrPut(text) { ChatLine(text, textWidth()) }

    @JvmStatic
    fun clicks(access: ChatGraphicsAccess): ChatGraphicsAccess = if (active()) clicks.also { it.access = access } else access

    /** Starts a drawing pass and returns its sink, or [access] itself while vanilla draws. After a pass with the own sink [finish] has to run. */
    @JvmStatic
    fun begin(ctx: GuiGraphicsExtractor, access: ChatGraphicsAccess): ChatGraphicsAccess {
        if (!active() || sink.busy) return access
        val scale = Minecraft.getInstance().window.guiScale
        if (guiScale != scale) {
            guiScale = scale
            forget()
        }
        if (lines.size > MAX_LINES) {
            lines.clear()
            for (row in shown.rows) row.line?.let { lines[it.source] = it }
        }
        sink.start(ctx, access)
        return sink
    }

    @JvmStatic
    fun finish(ctx: GuiGraphicsExtractor, ticks: Int) {
        val pose = ctx.pose()
        pose.pushMatrix()
        try {
            pose.set(sink.pose)
            if (sink.count > 0) draw(ctx, ticks)
            sink.replay()
        } catch (error: RuntimeException) {
            broken = true
            logger.error("The custom chat look failed, Minecraft draws the chat again", error)
        } finally {
            pose.popMatrix()
            sink.stop()
        }
    }

    /**
     * New lines only slide in while the chat is at its bottom and was not just opened or closed. Else old lines that come into view would
     * slide in too.
     */
    private fun draw(ctx: GuiGraphicsExtractor, ticks: Int) {
        ServerPalette.follow(Minecraft.getInstance().level)
        if (palette != ServerPalette.revision) {
            palette = ServerPalette.revision
            shown.invalidate()
        }
        if (ChatStyle.advance()) shown.invalidate()
        overlay.animate(sink, ticks, openedAt)
        shown.endFlash()
        val mc = Minecraft.getInstance()
        val open = mc.gui.screen() is ChatScreen
        val scroll = (mc.gui.hud.chat as ChatComponentAccessor).`tapestry$scroll`()
        if (open) place.set(sink.pose)
        val document = hud ?: WeaveUIHud(Looks.STYLES).also { hud = it }
        val fresh = shown.changed(sink) || open != wasOpen
        if (fresh) {
            if (open == wasOpen && scroll == 0 && lastScroll == 0 && ChatStyle.animation() != "off") shown.welcome(sink, ticks)
            shown.remember(sink)
        }
        wasOpen = open
        lastScroll = scroll
        val pose = ctx.pose()
        val scale = pose.m00().takeIf { it > 0f } ?: 1f
        val top = shown.rows[0].top - ChatStyle.PAD
        ctx.nextStratum()
        pose.pushMatrix()
        pose.translate(-ChatStyle.PAD.toFloat(), top.toFloat())
        pose.scale(1f / scale, 1f / scale)
        try {
            if (fresh) document.render { chat(shown, mc.user.name, open, ticks) }
            val panel = ChatStyle.frame()[StyleProp.CHAT_BOX.key] != "lines"
            val alpha = if (panel) ChatContent.boxAlpha(shown) else 0f
            if (panel) ChatStyle.effects.around(ctx, 0f, 0f, document, scale, alpha) { document.draw(ctx, 0f, 0f, scale) }
            else document.draw(ctx, 0f, 0f, scale)
        } finally {
            pose.popMatrix()
        }
        VanillaHud.cover(ctx, -ChatStyle.PAD.toFloat(), top.toFloat(), document.width, document.height)
        if (fresh) shown.measure()
        overlay.moving(ctx, shown, top.toFloat(), scale)
        overlay.natives(ctx, shown)
    }
}
