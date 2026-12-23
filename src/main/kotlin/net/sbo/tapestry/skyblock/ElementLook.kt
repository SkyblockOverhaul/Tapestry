package net.sbo.tapestry.skyblock

import net.sbo.tapestry.api.ElementStyle
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.api.StylePart
import net.sbo.tapestry.skyblock.scoreboard.Section

/**
 * Cached inline CSS per part of one element. Strings are built on the first rebuild after a style change.
 * Drawing never touches this class.
 */
internal class ElementLook(private val parts: List<StylePart> = emptyList()) {
    var source: ElementStyle = emptyMap()
        private set

    /** Changes with every style change. Views key their root on it so removed inline values never linger. */
    var revision = 0
        private set
    private val cache = HashMap<String, String>()

    /** The bar width of the last build. A linked bar follows the frame so the editor reads its width here. */
    var track = Looks.TRACK_WIDTH

    /** Returns true when the style changed and the element has to rebuild. */
    fun update(next: ElementStyle): Boolean {
        if (next === source) return false
        val changed = next != source
        source = next
        if (changed) {
            cache.clear()
            revision++
        }
        return changed
    }

    fun css(part: String): String = cache.getOrPut(part) { StyleProp.css(offered(part)) }

    /**
     * Stored values of properties the part no longer offers are skipped. An older save keeps them on disk.
     * They would show without a control to change them. Parts outside [parts] keep all values.
     */
    private fun offered(part: String): Map<String, String>? {
        val values = source[part] ?: return null
        val known = parts.firstOrNull { it.key == part } ?: return values
        return values.filterKeys { key -> known.props.any { it.key == key } }
    }

    fun color(part: String, prop: StyleProp): String? = source[part]?.get(prop.key)?.takeIf { StyleProp.validColor(it) }

    fun value(part: String, prop: StyleProp): String? = source[part]?.get(prop.key)
}

/** Part keys and the defaults shown in the Customize view. The defaults mirror skyblock.css. */
internal object Looks {
    const val FRAME = "frame"
    const val VALUE = "value"
    const val NAME = "name"
    const val BAR = "bar"
    const val TEXT = "text"
    /** Old part of the scoreboard title. Its values moved to the title section. */
    const val TITLE = "title"

    /** The All sections style of the scoreboard. */
    const val ROWS = "rows"

    private const val PANEL = "#0e0e10c7"
    private const val OUTLINE = "#ffffff59"

    /** Default fill of the overflow part of the merged mana bar. */
    const val OVERFLOW_COLOR = "#db68ffff"

    const val SECTIONS = "sections"
    const val DISPLAY = "display"

    /** Health shown as hearts. Only one of [BAR] and this part shows, see [SkyBlockElement.hiddenPart]. */
    const val HEARTS = "hearts"

    /** Default font of every text part. skyblock.css sets the same. */
    const val FONT = "inter"

    /** Default size of the stat icon in GUI pixels. */
    const val ICON_SIZE = 9

    /** Default color of the empty part of a bar. */
    const val TRACK_COLOR = "#3f4147ff"

    /** Bar width with the default frame. Without an own width the bar follows the frame width. */
    const val TRACK_WIDTH = 82

    /** The default end of a gradient fill. It is the fill color at 55 percent brightness. */
    fun shade(argb: Int): Int {
        fun channel(shift: Int) = (argb ushr shift and 255) * 11 / 20 shl shift
        return argb and -0x1000000 or channel(16) or channel(8) or channel(0)
    }

    /** Default color of Health above its maximum. */
    const val ABSORB_COLOR = "#ffc94dff"

    /** [extra] adds one stat specific color, the overflow fill of Mana or the absorption of Health. */
    private fun bar(extra: Pair<StyleProp, String>?) = StylePart(BAR, "Bar", linkedMapOf(
        StyleProp.WIDTH to TRACK_WIDTH.toString(), StyleProp.HEIGHT to "5", StyleProp.RADIUS to "2",
        StyleProp.BACKGROUND to TRACK_COLOR, StyleProp.FILL_MODE to "solid", StyleProp.FILL to "", StyleProp.FILL_END to "",
        StyleProp.RING_WIDTH to "0", StyleProp.RING_COLOR to OUTLINE, StyleProp.DROP to "0", StyleProp.DROP_COLOR to "#00000099"
    ).also {
        if (extra != null) it[extra.first] = extra.second
        it[StyleProp.FILL_IMAGE] = ""
        it[StyleProp.TRACK_IMAGE] = ""
        it[StyleProp.SMOOTH] = "false"
    })

    /** The frame image rows, the same for every frame. */
    private fun MutableMap<StyleProp, String>.withImage() = apply {
        this[StyleProp.IMAGE] = ""
        this[StyleProp.IMAGE_MODE] = "stretch"
        this[StyleProp.IMAGE_X] = StyleProp.CENTER.toString()
        this[StyleProp.IMAGE_Y] = StyleProp.CENTER.toString()
        this[StyleProp.SLICE] = StyleProp.DEFAULT_SLICE.toString()
        this[StyleProp.EDGE] = ""
        this[StyleProp.SLICE_FILL] = "true"
        this[StyleProp.SMOOTH] = "false"
    }

    val stat = statParts(null)
    val mana = statParts(StyleProp.OVERFLOW_FILL to OVERFLOW_COLOR)
    val health = statParts(StyleProp.ABSORB_FILL to ABSORB_COLOR) + StylePart(HEARTS, "Hearts", linkedMapOf(
        StyleProp.HEART_STYLE to "vector", StyleProp.HEART_COUNT to "10", StyleProp.HEART_ROW to "10", StyleProp.HEART_SIZE to "9",
        StyleProp.HEART_GAP to "0", StyleProp.GOLDEN to "true", StyleProp.PULSE to "true", StyleProp.FLASH to "true"
    ))

    private fun statParts(extra: Pair<StyleProp, String>?) = listOf(
        StylePart(FRAME, "Frame", linkedMapOf(
            StyleProp.WIDTH to "90", StyleProp.FRAME_HEIGHT to "", StyleProp.PADDING to "3", StyleProp.GAP to "2", StyleProp.RADIUS to "4",
            StyleProp.BACKGROUND to PANEL, StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE,
            StyleProp.ALIGN to "center"
        ).withImage()),
        StylePart(VALUE, "Value", linkedMapOf(StyleProp.FONT to FONT, StyleProp.COLOR to "", StyleProp.SIZE to "8", StyleProp.SHADOW to "false")),
        StylePart(NAME, "Name", linkedMapOf(
            StyleProp.LABEL to "text", StyleProp.ICON_SIZE to ICON_SIZE.toString(), StyleProp.TEXT_ALIGN to "center", StyleProp.ICON_OUTLINE to "false",
            StyleProp.FONT to FONT, StyleProp.COLOR to "#dbdee1ff", StyleProp.SIZE to "7", StyleProp.SHADOW to "false"
        )),
        bar(extra)
    )

    val extra = listOf(
        StylePart(FRAME, "Frame", linkedMapOf(
            StyleProp.FRAME_HEIGHT to "", StyleProp.PADDING to "3", StyleProp.RADIUS to "4", StyleProp.BACKGROUND to PANEL,
            StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE
        ).withImage()),
        StylePart(TEXT, "Text", linkedMapOf(StyleProp.FONT to FONT, StyleProp.COLOR to "#f2f3f5ff", StyleProp.SIZE to "8", StyleProp.SHADOW to "false"))
    )

    val inventory = listOf(
        StylePart(FRAME, "Frame", linkedMapOf(
            StyleProp.PADDING to "3", StyleProp.GAP to "1", StyleProp.RADIUS to "4", StyleProp.BACKGROUND to PANEL,
            StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE
        ).withImage()),
        StylePart("slots", "Slots", linkedMapOf(
            StyleProp.SLOT_SIZE to "20", StyleProp.RADIUS to "2", StyleProp.BACKGROUND to "#ffffff14",
            StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE, StyleProp.IMAGE to "", StyleProp.SMOOTH to "false"
        ))
    )

    val gear = listOf(
        StylePart(FRAME, "Frame", linkedMapOf(
            StyleProp.DIRECTION to "vertical", StyleProp.PADDING to "3", StyleProp.GAP to "1", StyleProp.RADIUS to "4",
            StyleProp.BACKGROUND to PANEL, StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE
        ).withImage()),
        StylePart("slots", "Slots", linkedMapOf(
            StyleProp.SLOT_SIZE to "20", StyleProp.RADIUS to "2", StyleProp.BACKGROUND to "#ffffff14",
            StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE, StyleProp.IMAGE to "", StyleProp.SMOOTH to "false"
        ))
    )

    val board = listOf(
        StylePart(FRAME, "Frame", linkedMapOf(
            StyleProp.WIDTH to "", StyleProp.FRAME_HEIGHT to "", StyleProp.MIN_WIDTH to "0", StyleProp.MIN_HEIGHT to "0",
            StyleProp.PADDING to "6", StyleProp.GAP to "2", StyleProp.RADIUS to "5",
            StyleProp.BACKGROUND to "#0e0e10d1", StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE,
            StyleProp.BORDER_SIDES to "false", StyleProp.BORDER_TOP to OUTLINE, StyleProp.BORDER_RIGHT to OUTLINE,
            StyleProp.BORDER_BOTTOM to OUTLINE, StyleProp.BORDER_LEFT to OUTLINE
        ).withImage()),
        StylePart(SECTIONS, "Sections", emptyMap()),
        StylePart(DISPLAY, "Display", linkedMapOf(
            StyleProp.SERVER_ICONS to ServerIcons.AUTO, StyleProp.COMPACT to "false",
            StyleProp.SEPARATORS to "off", StyleProp.TRIM_EDGES to "true",
            StyleProp.HIDE_TAB to "false", StyleProp.HIDE_CHAT to "false", StyleProp.HIDE_DEBUG to "false",
            StyleProp.OUTSIDE_SKYBLOCK to "false", StyleProp.EVERY_TICK to "false", StyleProp.CLICK_ACTIONS to "true"
        ))
    )

    /**
     * The style a scoreboard line shows for [section]. Null is All sections.
     * A section without own values shows the All sections value. Color and the title alignment fall back to the section.
     */
    fun sectionPart(section: Section?, all: Map<String, String>): StylePart {
        if (section == null) return StylePart(ROWS, "All sections", linkedMapOf(
            StyleProp.FONT to FONT, StyleProp.COLOR to "", StyleProp.SIZE to "9", StyleProp.SHADOW to "false", StyleProp.ALIGN to "left"
        ))
        val align = if (section == Section.TITLE) "center" else all[StyleProp.ALIGN.key] ?: "left"
        return StylePart(section.part, section.title, linkedMapOf(
            StyleProp.FONT to (all[StyleProp.FONT.key] ?: FONT),
            StyleProp.COLOR to (all[StyleProp.COLOR.key] ?: section.color), StyleProp.SIZE to (all[StyleProp.SIZE.key] ?: "9"),
            StyleProp.SHADOW to (all[StyleProp.SHADOW.key] ?: "false"), StyleProp.ALIGN to align
        ).apply {
            when (section) {
                Section.TITLE, Section.FOOTER, Section.CUSTOM -> put(StyleProp.CUSTOM_TEXT, "")
                Section.PURSE -> {
                    put(StyleProp.COMPACT, "false")
                    put(StyleProp.PIGGY_LABEL, "server")
                    put(StyleProp.HIDE_DUNGEON, "false")
                }
                Section.BANK, Section.GEMS, Section.BITS_AVAILABLE -> {
                    put(StyleProp.COMPACT, "false")
                    put(StyleProp.TAB_BALANCE, "true")
                }
                Section.BITS, Section.POWDER -> put(StyleProp.COMPACT, "false")
                Section.SLAYER -> put(StyleProp.HIDE_OUTSIDE_SLAYER, "false")
                Section.EVENT -> put(StyleProp.SORT_EVENTS, "true")
                Section.OTHER -> put(StyleProp.MARK_UNKNOWN, "false")
                Section.PET -> put(StyleProp.SHOW_LEVEL, "true")
                Section.PARTY -> put(StyleProp.SHOW_LEADER, "true")
                Section.MAYOR, Section.MINISTER -> put(StyleProp.PERKS, "true")
                Section.TIME -> put(StyleProp.CLOCK_24, "false")
                Section.DATE -> {
                    put(StyleProp.DATE_ORDER, "server")
                    put(StyleProp.COLORED_MONTH, "false")
                }
                else -> Unit
            }
            if (section.hasLabel) put(StyleProp.PREFIX, "")
        })
    }
}
