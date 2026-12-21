package net.sbo.tapestry.skyblock.statbars

import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.Anchor
import net.sbo.tapestry.api.HudLayout
import net.sbo.tapestry.api.ElementStyle
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.skyblock.ElementLook
import net.sbo.tapestry.skyblock.Looks
import net.sbo.tapestry.skyblock.SkyBlockElement
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.span
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/** What a stat shows. Only Health offers hearts in place of the bar. */
internal enum class StatMode {
    TEXT, BAR, BOTH, HEARTS, VALUE_HEARTS;

    val value get() = this == TEXT || this == BOTH || this == VALUE_HEARTS
    val hearts get() = this == HEARTS || this == VALUE_HEARTS

    companion object {
        fun from(value: String?) = when (value) {
            "BAR" -> BAR
            "BOTH" -> BOTH
            "HEARTS" -> HEARTS
            "VALUE_HEARTS" -> VALUE_HEARTS
            else -> TEXT
        }

        /** The mode for a shown value and a graphic: none, bar or hearts. */
        fun of(value: Boolean, bar: Boolean, hearts: Boolean) = when {
            hearts -> if (value) VALUE_HEARTS else HEARTS
            bar -> if (value) BOTH else BAR
            else -> TEXT
        }
    }
}

/**
 * A null [label] draws the value and bar without the stat name. Part styles come from [look] as cached inline CSS.
 * The Name part can show the stat icon instead of the name or both. The icon sits left of the value or the bar.
 * The icon is an SVG drawn at its exact pixel size, so it stays sharp. Its size is a property of the Name part.
 * The icon takes no height in the layout. It grows around the line center and never moves the value or the bar.
 * A linked bar fills the frame. A bar with its own width keeps it and the frame grows when it needs more room.
 * The root is keyed on the style revision so a reset value never lingers in the DOM.
 */
internal fun NodeBuilder.statView(stat: Stat, reading: Reading, mode: StatMode, label: String?, look: ElementLook) {
    val tint = stat.color
    val hearts = mode.hearts && stat == Stat.HEALTH
    val bar = mode != StatMode.TEXT
    val shown = if (mode.value) "value" else "bar"
    val labelMode = look.value(Looks.NAME, StyleProp.LABEL) ?: "text"
    val symbol = if (label != null && labelMode != "text") stat.symbol else null
    val name = if (label != null && labelMode != "icon") label else null
    val nameStyle = look.css(Looks.NAME)
    val iconSize = look.length(Looks.NAME, StyleProp.ICON_SIZE) ?: Looks.ICON_SIZE
    val beside = if (symbol != null && shown == "bar") iconSize + ICON_GAP else 0
    val width = if (hearts) heartsFrame(look, beside) else measure(look, bar, beside)
    val frame = "color: $tint; " + look.css(Looks.FRAME) + "width: " + width + "px;"
    div(className = "stat", style = frame, key = look.revision) {
        if (symbol != null) {
            div(className = "stat-line") {
                val source = if (look.value(Looks.NAME, StyleProp.ICON_OUTLINE) == "true") stat.outlined else stat.icon
                img(source, className = "stat-icon", alt = symbol, style = nameStyle + iconStyle(look, iconSize, shown == "value"))
                if (shown == "value") div(className = "stat-value", style = look.css(Looks.VALUE)) { value(stat, reading, look) }
                else if (hearts) hearts(reading, look) else track(stat, reading, tint, look)
            }
            if (shown == "value" && bar) { if (hearts) hearts(reading, look) else track(stat, reading, tint, look) }
        } else {
            if (shown == "value") div(className = "stat-value", style = look.css(Looks.VALUE)) { value(stat, reading, look) }
            if (name != null) div(className = "stat-name", style = nameStyle) { +name }
            if (hearts) hearts(reading, look) else if (bar) track(stat, reading, tint, look)
        }
        if (symbol != null && name != null) div(className = "stat-name", style = nameStyle) { +name }
    }
}

/**
 * Negative margins cancel the icon height so the line keeps the height of its value or bar.
 * Beside a [value] the icon centers on the digits instead of the line box. A Minecraft line is 9 units high.
 * The digits fill units 0.5 to 7.5, so their center sits one sixteenth of the font size above the box center.
 * Inter digits already sit at the center of its line box, so Inter needs no shift.
 * The shadow is a hard drop shadow. It copies the icon shape at build time and costs nothing per frame.
 * The outline is not a filter. It lives in its own SVG variant, see [Stat.outlined].
 */
private fun iconStyle(look: ElementLook, size: Int, value: Boolean): String {
    val minecraft = value && look.value(Looks.VALUE, StyleProp.FONT) == "minecraft"
    val font = if (minecraft) look.length(Looks.VALUE, StyleProp.SIZE) ?: VALUE_SIZE else 0
    val above = (size / 2f + font / 16f).roundToInt()
    val out = StringBuilder("width: ").append(size).append("px; height: ").append(size).append("px; margin-top: -")
        .append(above).append("px; margin-bottom: ").append(above - size).append("px;")
    if (look.value(Looks.NAME, StyleProp.SHADOW) == "true") out.append(ICON_SHADOW)
    return out.toString()
}

private const val ICON_SHADOW = " filter: drop-shadow(1px 1px 0px rgba(0, 0, 0, 0.75));"

private fun ElementLook.length(part: String, prop: StyleProp) = value(part, prop)?.toIntOrNull()?.coerceIn(prop.min, prop.max)

/**
 * Returns the frame width and stores the bar width in [ElementLook.track].
 * A linked bar has no own width and fills the frame inside padding and outline.
 * A bar with its own width keeps it and the frame grows when the bar needs more room. [beside] is the room of the icon left of the bar.
 */
private fun measure(look: ElementLook, bar: Boolean, beside: Int): Int {
    val frame = look.length(Looks.FRAME, StyleProp.WIDTH) ?: FRAME_WIDTH
    if (!bar) return frame
    val padding = look.length(Looks.FRAME, StyleProp.PADDING)?.times(2) ?: FRAME_PADDING
    val border = (look.length(Looks.FRAME, StyleProp.BORDER_WIDTH) ?: 0) * 2
    val room = padding + border + beside
    look.track = look.length(Looks.BAR, StyleProp.WIDTH) ?: (frame - room).coerceAtLeast(StyleProp.WIDTH.min)
    return maxOf(frame, look.track + room)
}

/**
 * Solid or gradient fill. Merged mana draws the overflow and the mana as two solid boxes side by side.
 * The mana box takes the rest of the fill so no gap shows between them. A gradient without an end color fades into a darker fill.
 */
/**
 * The track itself is transparent. Overflow and fill lie side by side. The empty part sits at the right end in the background color.
 * Health above its maximum spans maximum plus absorption. The part above the maximum takes the absorption color.
 * A background under the whole fill would show as a dark fringe along the rounded edge, so the empty part starts at the fill end.
 * A partly filled bar rounds the end of its fill like the track. The empty part then reaches one radius under it, so the curve
 * has the empty color behind it and never shows a step near the right corner.
 */
private fun NodeBuilder.track(stat: Stat?, reading: Reading, tint: String, look: ElementLook) {
    val maximum = reading.maximum ?: 0f
    val linked = look.value(Looks.BAR, StyleProp.WIDTH) == null
    val base = look.css(Looks.BAR) + if (StyleProp.ring(look.source[Looks.BAR]) > 0) "" else "background-color: transparent;"
    val style = if (linked) base + "width: " + look.track + "px;" else base
    val empty = StyleProp.rgba(look.color(Looks.BAR, StyleProp.BACKGROUND) ?: Looks.TRACK_COLOR) ?: "rgba(63, 65, 71, 1)"
    val fillImage = StyleProp.image(look.source[Looks.BAR], StyleProp.FILL_IMAGE)
    val emptyImage = StyleProp.image(look.source[Looks.BAR], StyleProp.TRACK_IMAGE)?.let {
        " background-image: " + StyleProp.url(it) + "; background-size: " + look.track + "px 100%; background-position: 100% 0; background-repeat: no-repeat;"
    }.orEmpty()
    div(className = "stat-track", style = style) {
        val minimum = if (reading.overflow > 0f) 1 else 0
        val fill = if (maximum > 0f) (reading.current / maximum * SCALE).roundToInt().coerceIn(minimum, SCALE) else 0
        if (absorbed(stat, reading)) {
            val base = (maximum / reading.current * SCALE).roundToInt().coerceIn(1, SCALE - 1)
            div(className = "stat-part", style = "width: " + percent(base) + "; background: " + fillColor(stat, tint, look) + ";" + reveal(fillImage, look, 0))
            div(className = "stat-rest", style = "background: " + absorption(look) + ";")
            return@div
        }
        val partial = fill in 1 until SCALE
        val radius = minOf(look.length(Looks.BAR, StyleProp.RADIUS) ?: BAR_RADIUS, (look.length(Looks.BAR, StyleProp.HEIGHT) ?: BAR_HEIGHT) / 2)
        if (fill < SCALE) {
            val rest = look.track * (SCALE - fill) / SCALE.toFloat() + if (partial) radius else 0
            div(className = "stat-empty", style = "width: " + tenths(minOf(rest, look.track.toFloat())) + "px; background: $empty;" + emptyImage)
        }
        if (fill > 0) {
            val color = fillColor(stat, tint, look)
            val boundary = if (reading.overflow > 0f) (reading.overflow / maximum * SCALE).roundToInt().coerceIn(1, fill) else 0
            val end = if (partial && radius > 0) " border-top-right-radius: ${radius}px; border-bottom-right-radius: ${radius}px;" else ""
            if (boundary > 0) {
                val overflow = StyleProp.rgba(look.color(Looks.BAR, StyleProp.OVERFLOW_FILL) ?: Looks.OVERFLOW_COLOR) ?: color
                div(className = "stat-part", style = "width: " + percent(boundary) + "; background: $overflow;" + (if (boundary == fill) end else "") + reveal(fillImage, look, 0))
            }
            if (boundary < fill) {
                div(className = "stat-part", style = "width: " + percent(fill - boundary) + "; background: $color;" + end + reveal(fillImage, look, boundary))
            }
        }
    }
}

/**
 * The fill image spans the whole bar and each fill part shows its own piece of it, so the fill reveals the image.
 * [from] is where the part starts in fill steps. Empty without an image.
 */
private fun reveal(image: String?, look: ElementLook, from: Int): String {
    if (image == null) return ""
    val offset = if (from == 0) "0" else "-" + tenths(look.track * from / SCALE.toFloat()) + "px"
    return " background-image: " + StyleProp.url(image) + "; background-size: " + look.track + "px 100%; background-position: " + offset +
        " 0; background-repeat: no-repeat;"
}

private fun tenths(value: Float): String {
    val steps = (value * 10f).roundToInt()
    return (steps / 10).toString() + "." + steps % 10
}

/** Health above its maximum comes from absorption. The bar then spans maximum plus absorption. */
private fun absorbed(stat: Stat?, reading: Reading): Boolean {
    val maximum = reading.maximum ?: return false
    return stat == Stat.HEALTH && !reading.estimated && maximum > 0f && reading.current > maximum
}

private fun absorption(look: ElementLook) =
    StyleProp.rgba(look.color(Looks.BAR, StyleProp.ABSORB_FILL) ?: Looks.ABSORB_COLOR) ?: "rgba(255, 201, 77, 1)"

/** The value text. With absorption the current value takes the absorption color and the maximum keeps the value color. */
private fun NodeBuilder.value(stat: Stat?, reading: Reading, look: ElementLook) {
    val slash = reading.text.indexOf('/')
    if (slash < 0 || !absorbed(stat, reading)) {
        +reading.text
        return
    }
    span(style = "color: " + absorption(look) + ";") { +reading.text.substring(0, slash) }
    +reading.text.substring(slash)
}

/** A solid fill or a gradient towards the stored or shaded end color. */
private fun fillColor(stat: Stat?, tint: String, look: ElementLook): String {
    val base = look.color(Looks.BAR, StyleProp.FILL) ?: stat?.color ?: tint
    val start = StyleProp.rgba(base) ?: tint
    val end = if (look.value(Looks.BAR, StyleProp.FILL_MODE) == "gradient") fadeEnd(look, base) else null
    return if (end == null) start else "linear-gradient(90deg, $start, $end)"
}

/** The stored end color or the fill color at lower brightness. */
private fun fadeEnd(look: ElementLook, base: String): String? {
    look.color(Looks.BAR, StyleProp.FILL_END)?.let { return StyleProp.rgba(it) }
    val argb = StyleProp.argb(base) ?: return null
    return StyleProp.rgba(StyleProp.color(Looks.shade(argb)))
}

/** Fill steps per bar. Fill widths are percentages of the track. */
private const val SCALE = 1000
private const val FRAME_WIDTH = 90
private const val FRAME_PADDING = 8
private const val ICON_GAP = 3
private const val BAR_RADIUS = 2
private const val BAR_HEIGHT = 5
private const val VALUE_SIZE = 8

private fun percent(steps: Int) = (steps / 10).toString() + "." + steps % 10 + "%"

/** Only a matching packet can replace the original message. Other action bar text remains vanilla. */
internal class StatBars(private val peaks: SessionPeaks) {
    val elements = Stat.entries.mapIndexedTo(ArrayList()) { index, stat ->
        val x = (index - 2) * 94f - 45f
        SkyBlockElement("tapestry:" + stat.name.lowercase(), stat.title, HudLayout(Anchor.BOTTOM, x, -98f), when (stat) {
            Stat.MANA -> Looks.mana
            Stat.HEALTH -> Looks.health
            else -> Looks.stat
        })
    }
    init {
        elements[Stat.HEALTH.ordinal].hiddenPart = Looks.HEARTS
    }

    val visible = ArrayList<SkyBlockElement>()
    var combineMana = false
        set(value) {
            if (field != value) changed = true
            field = value
        }
    var mergedOverflow: SkyBlockElement? = null
        private set
    private val numbers = NumberFormat.getNumberInstance(Locale.US)
    private var cachedMana: Reading? = null
    private var cachedOverflow = 0f
    private var cachedScale = 0f
    private var combined: Reading? = null

    /** The scale uses the highest Overflow Mana of this session, so spending overflow never lowers the maximum. */
    private fun combine(mana: Reading, overflow: Float): Reading {
        val scale = maxOf(peaks.peak(Stat.OVERFLOW.name), overflow)
        if (scale <= 0f) return mana
        if (cachedMana == mana && cachedOverflow == overflow && cachedScale == scale) return checkNotNull(combined)
        val current = mana.current + overflow
        val maximum = checkNotNull(mana.maximum) + scale
        val text = numbers.format(current.toDouble()) + "/" + numbers.format(maximum.toDouble())
        cachedMana = mana
        cachedOverflow = overflow
        cachedScale = scale
        return Reading(text, current, maximum, overflow, mana.estimated).also { combined = it }
    }

    private val extras = ExtraFields(elements)
    private val parser = ActionStats(peaks, extras)
    private val last = arrayOfNulls<Reading>(elements.size)
    private val modes = arrayOfNulls<StatMode>(elements.size)
    private var original: Component? = null
    private var remainder: Component? = null
    private var expires = 0
    private var changed = true
    private var previewing = false
    private var liveData = false
    private var previousFormats: Map<String, String> = emptyMap()
    private var previousNameless: Set<String> = emptySet()
    private var previousStyles: Map<String, ElementStyle> = emptyMap()

    fun reading(stat: Stat) = last[stat.ordinal] ?: samples[stat.ordinal]

    fun receive(message: Component, tick: Int) {
        if (message != original) {
            remainder = parser.parse(message)
            changed = true
        } else if (remainder === original) remainder = message
        original = message
        if (remainder !== message) expires = tick + 60
    }

    fun filter(message: Component?): Component? = if (message === original) remainder else message

    fun clear() {
        original = null
        remainder = null
        expires = 0
        changed = true
        visible.clear()
        mergedOverflow = null
        cachedMana = null
        combined = null
        extras.clear()
        parser.reset()
        Hearts.reset()
        last.fill(null)
        modes.fill(null)
        for (element in elements) element.clear()
    }

    fun refresh(
        tick: Int,
        preview: Boolean,
        formats: Map<String, String>,
        nameless: Set<String>,
        styles: Map<String, ElementStyle>
    ) {
        val fresh = tick < expires
        val names = nameless !== previousNameless
        val restyled = styles !== previousStyles
        if (!changed && !names && !restyled && preview == previewing && fresh == liveData && formats === previousFormats) return
        previousStyles = styles
        if (names) modes.fill(null)
        previousNameless = nameless
        previewing = preview
        liveData = fresh
        previousFormats = formats
        changed = false
        extras.refresh(fresh, preview, styles)
        val liveMana = parser.readings[Stat.MANA.ordinal]
        val mana = liveMana ?: if (preview) samples[Stat.MANA.ordinal] else null
        val merge = combineMana && mana?.maximum ?: 0f > 0f && StatMode.from(formats[Stat.MANA.name]) != StatMode.TEXT
        mergedOverflow = if (merge) elements[Stat.OVERFLOW.ordinal] else null
        val overflow = parser.readings[Stat.OVERFLOW.ordinal]?.current ?: if (preview) samples[Stat.OVERFLOW.ordinal].current else 0f
        for (i in Stat.entries.indices) {
            val stat = Stat.entries[i]
            val element = elements[i]
            val live = parser.readings[i]
            val reading = when {
                merge && stat == Stat.MANA -> combine(checkNotNull(mana), overflow)
                merge && stat == Stat.OVERFLOW -> null
                live != null -> live
                preview -> samples[i]
                else -> null
            }
            val mode = StatMode.from(formats[stat.name])
            val look = element.look
            val styleChanged = look.update(styles[element.id].orEmpty())
            if (reading == last[i] && mode == modes[i] && !styleChanged) continue
            last[i] = reading
            modes[i] = mode
            if (reading == null) {
                element.clear()
                continue
            }
            if (stat == Stat.HEALTH) element.hiddenPart = if (mode.hearts) Looks.BAR else Looks.HEARTS
            val label = if (stat.name in nameless) null else stat.title
            element.update { statView(stat, reading, mode, label, look) }
        }
        visible.clear()
        for (i in elements.indices) if (elements[i].present) visible.add(elements[i])
    }

    private companion object {
        val samples = listOf(
            Reading("850/1,000", 850f, 1000f), Reading("420", 420f, 600f),
            Reading("600/1,000", 600f, 1000f), Reading("120", 120f, 200f), Reading("95/124", 95f, 124f)
        )
    }
}
