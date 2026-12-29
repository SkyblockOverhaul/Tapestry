package net.sbo.tapestry.vanilla.chat

import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.element.effect.FrameEffects
import net.sbo.tapestry.skyblock.ServerIcons
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks

/** The style options of the custom chat and what the user chose for them. The input bar and the search field read their look here too. */
internal object ChatStyle {
    const val INPUT = "input"
    const val EXTRAS = "extras"
    const val PAD = 4
    const val ENTER_TICKS = 6
    const val VANILLA_WIDTH = 320
    private const val PANEL = "#0e0e10a6"
    private const val WHITE = "#ffffffff"
    private const val DEFAULT_HISTORY = 1000

    val parts = listOf(
        Looks.frame(StyleProp.CHAT_WIDTH to "$VANILLA_WIDTH", StyleProp.CHAT_BOX to "panel", StyleProp.CHAT_FIT to "false", background = PANEL, blurs = true),
        StylePart(Looks.TEXT, "Text", linkedMapOf(
            StyleProp.FONT to Looks.FONT, StyleProp.SIZE to "8", StyleProp.COLOR to WHITE, StyleProp.SELF_COLOR to "#7fc4d600",
            StyleProp.SHADOW to "true", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR, StyleProp.SERVER_ICONS to ServerIcons.AUTO
        ), mapOf(StyleProp.COLOR to "Plain text", StyleProp.SELF_COLOR to "Your name")),
        Looks.frame(
            StyleProp.CHAT_INPUT to "true", StyleProp.CHAT_INPUT_WIDTH to "chat", StyleProp.FONT to Looks.FONT, StyleProp.SIZE to "8",
            StyleProp.COLOR to WHITE, background = PANEL, key = INPUT, title = "Input", blurs = true
        ),
        StylePart(EXTRAS, "Extras", linkedMapOf(
            StyleProp.CHAT_REPEATS to "stack", StyleProp.CHAT_HISTORY to DEFAULT_HISTORY.toString(), StyleProp.CHAT_ANIMATION to "slide", StyleProp.CHAT_SEARCH to "true", StyleProp.CHAT_RIGHT_CLICK to "copy"
        ))
    )

    private val look = ElementLook(parts)
    val effects = FrameEffects(look)
    val inputEffects = FrameEffects(look, INPUT)
    val revision get() = look.revision

    var phase = 0
        private set

    var history = DEFAULT_HISTORY
        private set

    var width = VANILLA_WIDTH
        private set

    fun update(next: ElementStyle): Boolean {
        if (!look.update(next)) return false
        history = look.length(EXTRAS, StyleProp.CHAT_HISTORY) ?: DEFAULT_HISTORY
        width = look.length(Looks.FRAME, StyleProp.CHAT_WIDTH) ?: VANILLA_WIDTH
        return true
    }

    fun advance(): Boolean {
        if (!look.advance()) return false
        phase++
        return true
    }

    fun value(part: String, prop: StyleProp) = look.value(part, prop)

    fun css(part: String) = look.css(part)

    fun textCss(part: String) = StyleProp.css(look.source[part]?.filterKeys { it == StyleProp.FONT.key || it == StyleProp.COLOR.key })

    /** The font size never gets above [ChatLook.MAX_SIZE]. */
    fun size(part: String) = minOf(look.length(part, StyleProp.SIZE) ?: 8, ChatLook.MAX_SIZE)

    fun lineCss() = look.css(Looks.TEXT) + "font-size: ${size(Looks.TEXT)}px;" + if (shadow()) "" else "text-shadow: none;"

    fun frame() = look.source[Looks.FRAME].orEmpty()

    fun mention() = look.color(Looks.TEXT, StyleProp.SELF_COLOR)?.takeIf { !it.endsWith("00") }?.let(StyleProp::rgba)

    fun smooth() = ServerIcons.smooth(look.value(Looks.TEXT, StyleProp.SERVER_ICONS), look.value(Looks.TEXT, StyleProp.FONT))

    fun shadow() = look.value(Looks.TEXT, StyleProp.SHADOW) != "false"

    fun animation() = look.value(EXTRAS, StyleProp.CHAT_ANIMATION) ?: "slide"

    fun openClass() = when (animation()) {
        "off" -> ""
        "fade" -> "chat-fade"
        else -> "chat-slide"
    }
}
