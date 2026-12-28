package net.sbo.tapestry.twitch.frame

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ChatScreen
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.ServerWideElement
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.time.GameClock
import net.sbo.tapestry.twitch.TwitchChat
import net.sbo.tapestry.twitch.TwitchGuests
import net.sbo.tapestry.twitch.TwitchPlace
import net.sbo.tapestry.twitch.emote.SevenTv
import net.sbo.tapestry.twitch.emote.TwitchEmotes
import net.sbo.tapestry.twitch.message.Badge
import net.sbo.tapestry.twitch.message.TwitchMessage
import net.sbo.tapestry.twitch.message.TwitchPart
import net.sbo.tapestry.vanilla.chat.input.onChatScroll
import net.sbo.weaveui.core.dom.Element
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.span

/**
 * The Twitch chat in its own frame. It is an element like every other one, but it also shows outside SkyBlock.
 * The document is built again only for new messages, at most a few times per second. While the Minecraft chat is open it holds the whole
 * history and the mouse wheel scrolls it.
 */
internal object TwitchFrame {
    const val ID = "tapestry:twitch"
    private const val MESSAGES = "messages"
    private const val BOX = "box"
    private const val WIDTH = 180
    private const val HEIGHT = 120
    private const val BUILD_MS = 150L
    private const val SCROLL_LINES = 3
    private const val LINE_HEIGHT = 1.25f
    private const val SHARED = "both"
    private const val GUEST = "#4fd0e0ff"

    /** The opacity of the ground below a guest message, as the last digits of its color. */
    private const val GUEST_GROUND = "24"

    private val parts: List<StylePart> = listOf(
        Looks.frame(
            StyleProp.BOX_WIDTH to WIDTH.toString(), StyleProp.BOX_HEIGHT to HEIGHT.toString(), StyleProp.PADDING to "4", StyleProp.GAP to "2"
        ),
        StylePart(Looks.TEXT, "Text", linkedMapOf(
            StyleProp.FONT to Looks.FONT, StyleProp.SIZE to "8", StyleProp.COLOR to "#f2f3f5ff", StyleProp.SHADOW to "false", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR
        )),
        StylePart(MESSAGES, "Messages", linkedMapOf(
            StyleProp.TWITCH_NAMES to "twitch", StyleProp.NAME_COLOR to "#a970ffff", StyleProp.TWITCH_BADGES to "true",
            StyleProp.TWITCH_EMOTES to "true", StyleProp.TWITCH_SHARED to SHARED, StyleProp.GUEST_COLOR to GUEST, StyleProp.TWITCH_IN to TwitchMotion.DEFAULT_IN, StyleProp.TWITCH_FADE to TwitchMotion.DEFAULT_STAY,
            StyleProp.TWITCH_OUT to TwitchMotion.DEFAULT_OUT, StyleProp.TWITCH_OUT_TIME to TwitchMotion.DEFAULT_FADE.toString()
        )),
        StylePart(BOX, "Message box", linkedMapOf(
            StyleProp.BACKGROUND to "#00000000", StyleProp.RADIUS to "0", StyleProp.PADDING to "0", StyleProp.BORDER_WIDTH to "0",
            StyleProp.BORDER_COLOR to Looks.OUTLINE
        ))
    )

    private val frame = ServerWideElement(ID, "Twitch chat", HudLayout(Anchor.LEFT, 4f, -HEIGHT / 2f), parts)
    val element get() = frame.element

    var dirty = true
    private var editing = false
    private var chatOpen = false
    private val scroll = TwitchScroll()
    private val motion = TwitchMotion()
    val held get() = scroll.held

    val sevenTv: Boolean
        get() {
            val look = element?.look ?: return false
            return TwitchChat.settings.sevenTv && look.value(MESSAGES, StyleProp.TWITCH_EMOTES) != "false"
        }

    private var builtAt = 0L
    private var expires = Long.MAX_VALUE

    /** Runs once before Fabric closes the HUD registry. */
    fun install() {
        frame.install()
        onChatScroll(::scroll)
    }

    /** Takes the mouse wheel over the frame, up is positive. Without older messages, or beside the frame, the Minecraft chat keeps it. */
    private fun scroll(x: Double, y: Double, amount: Double): Boolean {
        val element = element?.takeIf { frame.hit(x, y) } ?: return false
        val box = element.editorBox ?: return false
        val lines = box.children.firstOrNull() as? Element ?: return false
        val limit = lines.box.height - box.box.contentHeight
        if (limit <= 0f && !scroll.held) return false
        val size = (element.look.length(Looks.TEXT, StyleProp.SIZE) ?: 8) * LINE_HEIGHT
        val step = if (Minecraft.getInstance().hasShiftDown()) size else size * SCROLL_LINES
        if (scroll.move(amount.toFloat() * step, limit, TwitchChat.messages.lastOrNull()?.at ?: 0L)) {
            dirty = true
            builtAt = 0L
            refresh(false)
        }
        return true
    }

    fun configure(settings: EditorSettings) {
        if (!Tapestry.enabled || TwitchChat.settings.place != TwitchPlace.FRAME) {
            save()
            return clear()
        }
        if (frame.update(settings)) dirty = true
        if (Minecraft.getInstance().gui.screen() is HudEditorScreen) refresh(true)
    }

    fun save() = frame.save()

    fun clear() {
        scroll.reset()
        frame.clear()
    }

    /**
     * Runs every tick. Without news it only compares a few values. With [editor] it shows examples in place of an empty chat and builds
     * without a limit. An element nobody can see is only built once it shows again.
     */
    fun refresh(editor: Boolean) {
        val element = element ?: return
        val now = GameClock.now()
        if (editor != editing) {
            editing = editor
            dirty = true
        }
        val open = !editor && Minecraft.getInstance().gui.screen() is ChatScreen
        if (open != chatOpen) {
            chatOpen = open
            scroll.reset()
            dirty = true
            builtAt = 0L
        }
        if (!editor && (element.hidden || element.inactive)) {
            dirty = true
            return
        }
        if (element.look.advance()) dirty = true
        if (!dirty && now < expires || !editor && !element.look.moving && now - builtAt < BUILD_MS) return
        dirty = false
        builtAt = now
        val look = element.look
        motion.read(look, MESSAGES)
        val still = editor || open
        val stay = motion.stay.takeUnless { still }
        val all = if (editor && TwitchChat.messages.isEmpty()) examples else TwitchChat.messages
        val size = look.length(Looks.TEXT, StyleProp.SIZE) ?: 8
        val height = look.length(Looks.FRAME, StyleProp.BOX_HEIGHT) ?: HEIGHT
        val shown = if (open) scroll.shown(all) else all.takeLast(height / size + 1).filter { stay == null || now - it.at < stay }
        expires = if (stay == null) Long.MAX_VALUE else shown.minOfOrNull { motion.nextChange(it.at, now) } ?: Long.MAX_VALUE
        if (shown.isEmpty()) {
            if (element.present) element.clear()
            return
        }
        val text = look.css(Looks.TEXT) + look.css(BOX)
        val example = if (editor) motion.example(look) else ""
        val leaving = if (still) "" else motion.frame(shown.last().at, now)
        val names = if (look.value(MESSAGES, StyleProp.TWITCH_NAMES) == "one") look.color(MESSAGES, StyleProp.NAME_COLOR) ?: "#a970ffff" else null
        val badges = look.value(MESSAGES, StyleProp.TWITCH_BADGES) != "false"
        val emotes = look.value(MESSAGES, StyleProp.TWITCH_EMOTES) != "false"
        val shared = look.value(MESSAGES, StyleProp.TWITCH_SHARED) ?: SHARED
        val guestColor = look.color(MESSAGES, StyleProp.GUEST_COLOR) ?: GUEST
        val guest = guestBox(guestColor)
        val gap = "gap: ${look.length(Looks.FRAME, StyleProp.GAP) ?: 2}px; "
        element.update {
            div(className = "twitch", style = look.css(Looks.FRAME) + leaving, key = look.revision) {
                div(className = "twitch-lines", style = gap + "top: ${scroll.back}px;") {
                    for (message in shown) {
                        val moves = if (editor) example else motion.css(message.at, now, still)
                        val marked = shared != "off" && message.guest != null
                        div(className = "twitch-line", style = text + (if (marked) guest else "") + moves, key = message) {
                            if (marked) source(message.guest, shared, guestColor)
                            line(message, names, badges, emotes)
                        }
                    }
                }
                if (scroll.waiting > 0) div(className = "twitch-new") { +"${scroll.waiting} new" }
            }
        }
    }

    /** The bar and the light ground that set the messages of another channel apart from the own ones. */
    private fun guestBox(color: String): String {
        val ground = StyleProp.rgba(color.dropLast(2) + GUEST_GROUND)
        return "border-left: 2px solid ${StyleProp.rgba(color)}; padding-left: 3px; background-color: $ground; "
    }

    /** The picture and the name of the channel a message was written in. Without a picture the name shows in any case. */
    private fun NodeBuilder.source(room: String, shared: String, color: String) {
        val guest = TwitchGuests.of(room)
        val picture = if (shared == "name") null else guest?.picture?.let(TwitchEmotes::src)
        val name = guest?.name ?: TwitchGuests.UNKNOWN
        if (picture != null) img(picture, className = "twitch-picture", alt = name)
        if (picture == null || shared != "picture") span(className = "twitch-source", style = "color: ${StyleProp.rgba(color)};") { +"$name " }
    }

    /** [names] is the one color for all names, or null for the colors from Twitch. */
    private fun NodeBuilder.line(message: TwitchMessage, names: String?, badges: Boolean, emotes: Boolean) {
        if (message.event) {
            span(className = "twitch-event") { content(message, emotes) }
            return
        }
        if (badges) for (badge in message.badges) img(badge.icon, className = "twitch-badge", style = "color: ${badge.color};", alt = badge.title)
        val color = "color: " + (names?.let(StyleProp::rgba) ?: "#%06x".format(message.color)) + ";"
        span(className = "twitch-name", style = color) { +message.name }
        if (message.action) span(style = color) {
            +" "
            content(message, emotes)
        } else {
            +": "
            content(message, emotes)
        }
    }

    /** An emote without a picture shows its name. Emotes that lie on top of another one share a box with it. */
    private fun NodeBuilder.content(message: TwitchMessage, emotes: Boolean) {
        val parts = if (sevenTv) SevenTv.parts(message) else message.parts
        var i = 0
        while (i < parts.size) {
            val part = parts[i++]
            val first = i
            while (i < parts.size && parts[i].over) i++
            val above = parts.subList(first, i)
            val src = if (emotes) part.emote?.let(TwitchEmotes::src) else null
            when {
                src == null -> +above.fold(part.text) { text, top -> text + " " + top.text }
                above.isEmpty() -> img(src, className = "twitch-emote", alt = part.text)
                else -> span(className = "twitch-stack") {
                    img(src, className = "twitch-emote", alt = part.text)
                    for (top in above) top.emote?.let(TwitchEmotes::src)?.let { img(it, className = "twitch-over", alt = top.text) }
                }
            }
        }
    }

    private val examples = listOf(
        TwitchMessage("", "", "Moderator", 0x3ECF74, listOf(Badge.MODERATOR), listOf(TwitchPart("This is your Twitch chat"))),
        TwitchMessage("", "", "Viewer", 0x5CA8FF, emptyList(), listOf(TwitchPart("Longer messages wrap into the next line of the frame"))),
        TwitchMessage("", "", "", TwitchLines.PURPLE, emptyList(), listOf(TwitchPart("Subscriber subscribed for 6 months!")), event = true),
        TwitchMessage("", "", "Guest", 0xF0883E, emptyList(), listOf(TwitchPart("Hi from the other chat")), guest = TwitchGuests.EXAMPLE),
        TwitchMessage("", "", "Subscriber", 0xFF7F50, listOf(Badge.VIP, Badge.SUBSCRIBER), listOf(TwitchPart("Good luck with the drop!")))
    )
}
