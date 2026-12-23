package net.sbo.tapestry.vanilla.chat

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.ChatComponent.ChatGraphicsAccess
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.util.ARGB
import net.minecraft.util.FormattedCharSequence
import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.StylePart
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.mixin.ChatComponentAccessor
import net.sbo.tapestry.skyblock.ElementLook
import net.sbo.tapestry.skyblock.Looks
import net.sbo.tapestry.skyblock.ServerIcons
import net.sbo.tapestry.skyblock.ServerIcons.serverText
import net.sbo.tapestry.skyblock.tablist.ServerPalette
import net.sbo.tapestry.skyblock.tablist.TabContent
import net.sbo.tapestry.skyblock.tablist.TextPart
import net.sbo.tapestry.vanilla.LayerReplacement
import net.sbo.tapestry.vanilla.TextLayer.Companion.withImage
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dom.Ref
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span
import net.sbo.weaveui.fabric.WeaveUIHud
import org.joml.Matrix3x2f
import org.joml.Vector2f
import java.util.IdentityHashMap
import kotlin.math.roundToInt

/**
 * The custom look of the chat. It changes only how the lines Minecraft already placed are drawn, see [ChatSink].
 * No message is read from a packet, changed, filtered or kept here. Wrapping, line height, scrolling, fading and clicks stay vanilla.
 * The document is built again only when a line, its place or its fading step changed. Between that a frame compares the lines
 * by reference and draws the cached commands. Any error switches the look off until the next change, then vanilla draws again.
 */
internal object ChatLook : LayerReplacement {
    const val INPUT = "input"
    const val EXTRAS = "extras"
    private const val PANEL = "#0e0e10a6"
    private const val OUTLINE = "#ffffff59"
    private const val WHITE = "#ffffffff"
    private const val PAD = 4
    private const val ALPHA_STEPS = 16
    private const val MAX_LINES = 512
    private const val LIVE_TICKS = 2
    private const val DEFAULT_HISTORY = 1000
    private const val ENTER_TICKS = 6
    private const val FLASH_MS = 700L
    private val STYLES = listOf("tapestry:skyblock.css")
    private val logger = System.getLogger("Tapestry")

    /** Lines above this size would overlap, because the line height belongs to Minecraft. */
    const val MAX_SIZE = 10

    override val parts = listOf(
        StylePart(Looks.FRAME, "Frame", linkedMapOf(
            StyleProp.CHAT_BOX to "panel", StyleProp.CHAT_FIT to "false", StyleProp.RADIUS to "4", StyleProp.BACKGROUND to PANEL,
            StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE
        ).withImage()),
        StylePart(Looks.TEXT, "Text", linkedMapOf(
            StyleProp.FONT to Looks.FONT, StyleProp.SIZE to "8", StyleProp.COLOR to WHITE, StyleProp.SELF_COLOR to "#7fc4d600",
            StyleProp.SHADOW to "true", StyleProp.SERVER_ICONS to ServerIcons.AUTO
        ), mapOf(StyleProp.COLOR to "Plain text", StyleProp.SELF_COLOR to "Your name")),
        StylePart(INPUT, "Input", linkedMapOf(
            StyleProp.CHAT_INPUT to "true", StyleProp.CHAT_INPUT_WIDTH to "chat", StyleProp.FONT to Looks.FONT, StyleProp.SIZE to "8",
            StyleProp.COLOR to WHITE, StyleProp.RADIUS to "4", StyleProp.BACKGROUND to PANEL, StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE
        ).withImage()),
        StylePart(EXTRAS, "Extras", linkedMapOf(
            StyleProp.CHAT_REPEATS to "stack", StyleProp.CHAT_HISTORY to DEFAULT_HISTORY.toString(), StyleProp.CHAT_ANIMATION to "slide", StyleProp.CHAT_SEARCH to "true", StyleProp.CHAT_RIGHT_CLICK to "copy"
        ))
    )

    private val look = ElementLook(parts)

    override var enabled = false
        private set
    private var broken = false
    private var hud: WeaveUIHud? = null
    private var built = false
    private val lines = IdentityHashMap<FormattedCharSequence, ChatLine>()
    private val sink = ChatSink(::line)
    private val clicks = Clicks()

    /** The rows of the last build and the revision of their lines. */
    private val shown = ArrayList<ChatRow>()
    private val revisions = ArrayList<Int>()
    private val nodes = ArrayList<Ref<Element?>>()
    private var shownRight = 0
    private var checkedAt = 0
    private var palette = -1

    /** Text widths depend on it, so a change measures every line again. */
    private var guiScale = 0

    override fun toggle(settings: EditorSettings, on: Boolean) = settings.copy(customChat = on)

    override fun configure(settings: EditorSettings) {
        enabled = settings.customChat
        if (look.update(settings.styles[VanillaHud.chat.id].orEmpty())) {
            history = look.value(EXTRAS, StyleProp.CHAT_HISTORY)?.toIntOrNull()
                ?.coerceIn(StyleProp.CHAT_HISTORY.min, StyleProp.CHAT_HISTORY.max) ?: DEFAULT_HISTORY
            broken = false
            forget()
        }
        if (!enabled) release()
    }

    private var stacked = false

    /**
     * Wraps the history again when stacking starts or ends, also through entering or leaving SkyBlock. Else old repeats stay
     * apart and their counters begin again. An open chat waits, because a new wrap scrolls it down.
     */
    fun follow(mc: Minecraft) {
        val now = stacking()
        if (now == stacked || mc.level == null || mc.gui.screen() is ChatScreen) return
        stacked = now
        mc.gui.hud.chat.rescaleChat()
    }

    val revision get() = look.revision
    private var history = DEFAULT_HISTORY

    /**
     * How many lines Minecraft keeps. Never below [original], so a mod that raises the limit further stays in charge.
     * It also holds outside SkyBlock and while a layout loads, else a visit to the lobby would cut the history for good.
     */
    @JvmStatic
    fun limit(original: Int) = if (enabled && Tapestry.wanted) maxOf(original, history) else original

    /** Counts how often the chat was opened, so an opening animation runs once each time. */
    var opens = 0
        private set
    private var wasOpen = false
    private var lastScroll = 0
    private var flashed: List<FormattedCharSequence> = emptyList()
    private var flashUntil = 0L

    /** The place of the lines on the screen in the last frame with an open chat. */
    private val place = Matrix3x2f()

    fun opened() {
        opens++
        built = false
    }

    fun value(part: String, prop: StyleProp) = look.value(part, prop)

    fun css(part: String) = look.css(part)

    /** Only what the text of [part] needs, without its box. */
    fun textCss(part: String) = StyleProp.css(look.source[part]?.filterKeys { it == StyleProp.FONT.key || it == StyleProp.COLOR.key })

    fun inputLook() = active() && look.value(INPUT, StyleProp.CHAT_INPUT) != "false"

    /** True while repeated messages join into one line with a counter. */
    fun stacking() = active() && look.value(EXTRAS, StyleProp.CHAT_REPEATS) != "off"

    private fun animation() = look.value(EXTRAS, StyleProp.CHAT_ANIMATION) ?: "slide"

    fun openClass() = when (animation()) {
        "off" -> ""
        "fade" -> "chat-fade"
        else -> "chat-slide"
    }

    /** Draws the custom input bar. Returns false when vanilla draws its own. */
    @JvmStatic
    fun bar(ctx: GuiGraphicsExtractor, x0: Int, y0: Int, x1: Int, y1: Int): Boolean {
        if (!inputLook() || ChatInput.chat == null || y1 - y0 != ChatInput.HEIGHT) return false
        val right = ChatSearch.inputRight(x1 + x0)
        val left = if (look.value(INPUT, StyleProp.CHAT_INPUT_WIDTH) == "full") x0 else 0
        ChatInput.bar(ctx, left, y0, right - left, y1 - y0)
        return true
    }

    /** The wrapped line at a place on the screen while the chat is open. */
    fun lineAt(x: Double, y: Double): FormattedCharSequence? {
        val point = place.invert(Matrix3x2f()).transformPosition(Vector2f(x.toFloat(), y.toFloat()))
        if (point.x < -PAD || point.x >= shownRight) return null
        return shown.firstOrNull { point.y >= it.top && point.y < it.bottom }?.line?.source
    }

    /** Marks the lines of a copied message for a moment. */
    fun flash(source: List<FormattedCharSequence>) {
        flashed = source
        flashUntil = System.currentTimeMillis() + FLASH_MS
        built = false
    }

    override fun release() {
        hud?.unmount()
        hud = null
        broken = false
        forget()
    }

    private fun forget() {
        built = false
        lines.clear()
        shown.clear()
        revisions.clear()
    }

    fun active() = enabled && !broken && Tapestry.enabled &&
        (VanillaHud.inSkyBlock() || Minecraft.getInstance().gui.screen() is HudEditorScreen)

    private fun line(text: FormattedCharSequence) = lines.getOrPut(text) { ChatLine(text) }

    /** The sink for this pass. The original one comes back while vanilla draws. */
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
            for (row in shown) row.line?.let { lines[it.source] = it }
        }
        sink.start(ctx, access)
        return sink
    }

    /** Clicks go through the same invisible texts as the tooltips. */
    @JvmStatic
    fun clicks(access: ChatGraphicsAccess): ChatGraphicsAccess = if (active()) clicks.also { it.access = access } else access

    private class Clicks : ChatGraphicsAccess {
        var access: ChatGraphicsAccess? = null

        override fun updatePose(consumer: java.util.function.Consumer<org.joml.Matrix3x2f>) {
            access?.updatePose(consumer)
        }

        override fun fill(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
            access?.fill(x0, y0, x1, y1, color)
        }

        override fun handleMessage(textY: Int, opacity: Float, text: FormattedCharSequence) =
            access?.handleMessage(textY, opacity, lines[text]?.takeIf { it.measured }?.hit ?: text) ?: false

        override fun handleTag(x0: Int, y0: Int, x1: Int, y1: Int, opacity: Float, tag: net.minecraft.client.multiplayer.chat.GuiMessageTag) {
            access?.handleTag(x0, y0, x1, y1, opacity, tag)
        }

        override fun handleTagIcon(
            x: Int, y: Int, force: Boolean, tag: net.minecraft.client.multiplayer.chat.GuiMessageTag,
            icon: net.minecraft.client.multiplayer.chat.GuiMessageTag.Icon
        ) {
            access?.handleTagIcon(x, y, force, tag, icon)
        }
    }

    /** Draws the remembered lines after Minecraft finished its pass. */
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
            logger.log(System.Logger.Level.ERROR, "The custom chat look failed, Minecraft draws the chat again", error)
        } finally {
            pose.popMatrix()
            sink.stop()
        }
    }

    private fun step(alpha: Float) = (alpha * ALPHA_STEPS).roundToInt()

    private fun changed(): Boolean {
        if (!built || shown.size != sink.count || shownRight != sink.right) return true
        for (i in shown.indices) {
            val old = shown[i]
            val row = sink.rows[i]
            if (old.line !== row.line || old.top != row.top || old.bottom != row.bottom || step(old.alpha) != step(row.alpha) ||
                revisions[i] != row.line?.revision
            ) return true
        }
        return false
    }

    /** Lines a host animates get their current colors, ten times per second. */
    private fun animate(ticks: Int) {
        if (ticks - checkedAt in 0 until LIVE_TICKS) return
        checkedAt = ticks
        val host = Tapestry.host ?: return
        for (i in 0 until sink.count) {
            val line = sink.rows[i].line ?: continue
            host.animatedText(line.source)?.let(line::recolor)
        }
    }

    private fun draw(ctx: GuiGraphicsExtractor, ticks: Int) {
        ServerPalette.follow(Minecraft.getInstance().level)
        if (palette != ServerPalette.revision) {
            palette = ServerPalette.revision
            built = false
        }
        animate(ticks)
        if (flashed.isNotEmpty() && System.currentTimeMillis() > flashUntil) {
            flashed = emptyList()
            built = false
        }
        val mc = Minecraft.getInstance()
        val open = mc.gui.screen() is ChatScreen
        val scroll = (mc.gui.hud.chat as ChatComponentAccessor).`tapestry$scroll`()
        if (open) place.set(sink.pose)
        val document = hud ?: WeaveUIHud(STYLES).also { hud = it }
        val fresh = changed() || open != wasOpen
        if (fresh) {
            if (open == wasOpen && scroll == 0 && lastScroll == 0 && animation() != "off") welcome(ticks)
            remember()
        }
        wasOpen = open
        lastScroll = scroll
        val pose = ctx.pose()
        val scale = pose.m00().takeIf { it > 0f } ?: 1f
        val top = shown[0].top - PAD
        ctx.nextStratum()
        pose.pushMatrix()
        pose.translate(-PAD.toFloat(), top.toFloat())
        pose.scale(1f / scale, 1f / scale)
        try {
            if (fresh) document.render { chat(mc.user.name, open, ticks) }
            document.draw(ctx, 0f, 0f, scale)
        } finally {
            pose.popMatrix()
        }
        VanillaHud.cover(ctx, -PAD.toFloat(), top.toFloat(), document.width, document.height)
        if (fresh) for (i in shown.indices) {
            val line = shown[i].line ?: continue
            if (!line.measured) nodes[i].current?.let(line::measure)
        }
        natives(ctx)
    }

    /** Runs in a font only Minecraft knows. Their place in the row was kept free with their exact width. */
    private fun natives(ctx: GuiGraphicsExtractor) {
        val font = Minecraft.getInstance().font
        val shadow = look.value(Looks.TEXT, StyleProp.SHADOW) != "false"
        for (row in shown) {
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

    /** Lines that were not there in the last build and lie at the bottom just arrived. */
    private fun welcome(ticks: Int) {
        if (shown.isEmpty()) return
        for (i in sink.count - 1 downTo 0) {
            val line = sink.rows[i].line ?: return
            if (shown.any { it.line?.source === line.source }) return
            line.enteredAt = ticks
        }
    }

    private fun remember() {
        built = true
        while (shown.size > sink.count) shown.removeLast()
        while (shown.size < sink.count) shown += ChatRow()
        revisions.clear()
        for (i in shown.indices) {
            val from = sink.rows[i]
            val to = shown[i]
            to.top = from.top
            to.bottom = from.bottom
            to.textY = from.textY
            to.alpha = from.alpha
            to.line = from.line
            revisions += from.line?.revision ?: 0
        }
        while (nodes.size < shown.size) nodes += Ref<Element?>(null)
        shownRight = sink.right
    }

    private fun NodeBuilder.chat(own: String, open: Boolean, ticks: Int) {
        val frame = look.source[Looks.FRAME].orEmpty()
        val panel = frame[StyleProp.CHAT_BOX.key] != "lines"
        val fit = frame[StyleProp.CHAT_FIT.key] == "true"
        val options = Minecraft.getInstance().options
        val full = (options.chatOpacity().get().toFloat() * 0.9f + 0.1f).coerceAtLeast(0.1f)
        val box = look.css(Looks.FRAME)
        val size = (look.value(Looks.TEXT, StyleProp.SIZE)?.toIntOrNull() ?: 8).coerceIn(StyleProp.SIZE.min, MAX_SIZE)
        val css = look.css(Looks.TEXT) + "font-size: ${size}px;"
        val smooth = ServerIcons.smooth(look.value(Looks.TEXT, StyleProp.SERVER_ICONS), look.value(Looks.TEXT, StyleProp.FONT))
        val shadow = look.value(Looks.TEXT, StyleProp.SHADOW) != "false"
        val mention = look.color(Looks.TEXT, StyleProp.SELF_COLOR)?.takeIf { !it.endsWith("00") }?.let(StyleProp::rgba)
        val width = if (fit) "" else "min-width: ${shownRight - PAD}px;"
        div(className = "chat " + if (open) openClass() else "", style = css + if (shadow) "" else "text-shadow: none;", key = "${look.revision}/$opens/$open") {
            if (panel) div(className = "chat-box", style = box + "opacity: " + percent(shown.maxOf { it.alpha } / full), key = "box")
            for (i in shown.indices) {
                val row = shown[i]
                val line = row.line ?: continue
                val gap = if (i == 0) 0 else (row.top - shown[i - 1].bottom).coerceAtLeast(0)
                div(className = "chat-row", key = line, ref = nodes[i],
                    style = "height: ${row.bottom - row.top}px; margin-top: ${gap}px; opacity: ${percent(row.alpha)}; $width") {
                    if (!panel) div(className = "chat-box chat-line", style = box)
                    if (mention != null && TabContent.mentions(line.text, own)) div(className = "chat-box chat-line", style = "background-color: $mention;")
                    if (flashed.any { it === line.source }) div(className = "chat-box chat-line chat-flash")
                    content(line, smooth, shadow, ticks)
                }
            }
        }
    }

    private fun NodeBuilder.content(line: ChatLine, smooth: Boolean, shadow: Boolean, ticks: Int) {
        val rule = line.rule
        if (rule != null) {
            val color = rule.color?.let { "#%06x".format(ServerPalette.of(it.value and 0xFFFFFF)) } ?: "#ffffff"
            div(className = "chat-text", style = "margin-left: ${line.margin}px; width: ${line.width}px; height: 1px; background-color: $color;")
            return
        }
        val center = if (line.centered) " width: ${line.width}px; text-align: center;" else ""
        val entering = if (ticks - line.enteredAt in 0 until ENTER_TICKS) " " + openClass() else ""
        val found = marks(line)
        var at = 0
        div(className = "chat-text$entering", style = "margin-left: ${line.margin}px;$center") {
            for (run in line.runs) {
                val from = at
                at += run.text.length
                if (run.native) {
                    val width = Minecraft.getInstance().font.width(run.sequence)
                    span(className = "chat-gap", style = "width: ${width}px;", ref = run.node)
                    continue
                }
                val style = run.style
                val part = TextPart(run.text, style.color?.let { ServerPalette.of(it.value and 0xFFFFFF) }, style.isBold, style.isItalic, style.isUnderlined, style.isStrikethrough)
                span(style = part.css(null), ref = run.node) {
                    if (style.isObfuscated) +("§k" + run.text)
                    else if (found.isEmpty()) serverText(run.text, smooth, shadow)
                    else marked(run.text, from, found, smooth, shadow)
                }
            }
        }
    }

    /** Where the search text stands in the runs of [line]. */
    private fun marks(line: ChatLine): List<IntRange> {
        val query = ChatHistory.query
        if (query.isEmpty()) return emptyList()
        val text = line.runs.joinToString("") { it.text }.lowercase()
        return generateSequence(text.indexOf(query).takeIf { it >= 0 }) { last -> text.indexOf(query, last + query.length).takeIf { it >= 0 } }
            .map { it until it + query.length }.toList()
    }

    /** Text with the search hits on a colored ground. [from] is its place in the line. */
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

    private fun percent(value: Float) = (value.coerceIn(0f, 1f) * 100f).roundToInt().toString() + "%"
}
