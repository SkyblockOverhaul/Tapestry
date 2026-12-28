package net.sbo.tapestry.style

import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.ServerIcons
import net.sbo.tapestry.skyblock.scoreboard.Section

/**
 * The style parts of the elements Tapestry draws: their keys, their tabs in the editor and the defaults shown there.
 * The defaults mirror skyblock.css, so a changed one has to change there too.
 */
internal object Looks {
    /** The stylesheets of everything Tapestry draws on the HUD. */
    val STYLES = listOf("tapestry:skyblock.css")

    const val FRAME = "frame"
    const val VALUE = "value"
    const val NAME = "name"
    const val BAR = "bar"
    const val TEXT = "text"
    const val HEARTS = "hearts"
    const val SECTIONS = "sections"
    const val DISPLAY = "display"
    const val ROWS = "rows"
    const val SLOTS = "slots"
    const val PANEL = "#0e0e10c7"
    const val CLEAR_PANEL = "#0e0e1000"
    const val OUTLINE = "#ffffff59"
    const val FONT = "inter"
    const val ICON_SIZE = 9
    const val TRACK_COLOR = "#3f4147ff"
    const val TRACK_WIDTH = 82
    const val OVERFLOW_COLOR = "#db68ffff"
    const val ABSORB_COLOR = "#ffc94dff"
    const val FOREIGN_PADDING = 3

    val stat = statParts(null)
    val number = stat.filter { it.key != BAR }
    val mana = statParts(StyleProp.OVERFLOW_FILL to OVERFLOW_COLOR)

    val health = statParts(StyleProp.ABSORB_FILL to ABSORB_COLOR) + StylePart(HEARTS, "Hearts", linkedMapOf(
        StyleProp.HEART_STYLE to "vector", StyleProp.HEART_COUNT to "10", StyleProp.HEART_ROW to "10", StyleProp.HEART_SIZE to "9",
        StyleProp.HEART_GAP to "0", StyleProp.GOLDEN to "true", StyleProp.GOLDEN_PLACE to "below", StyleProp.PULSE to "true", StyleProp.FLASH to "true"
    ))

    val extra = listOf(
        frame(StyleProp.FRAME_HEIGHT to "", StyleProp.PADDING to "3", grows = true),
        StylePart(TEXT, "Text", linkedMapOf(StyleProp.FONT to FONT, StyleProp.COLOR to "#f2f3f5ff", StyleProp.SIZE to "8", StyleProp.SHADOW to "false", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR))
    )

    val text = listOf(
        StylePart(TEXT, "Text", linkedMapOf(
            StyleProp.CUSTOM_TEXT to "", StyleProp.FONT to FONT, StyleProp.COLOR to "#f2f3f5ff", StyleProp.SIZE to "8", StyleProp.SHADOW to "false", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR,
            StyleProp.ALIGN to "left"
        )),
        frame(StyleProp.ELEMENT_NAME to "", StyleProp.FRAME_HEIGHT to "", StyleProp.PADDING to "3", grows = true)
    )

    private val slots = StylePart(SLOTS, "Slots", linkedMapOf(
        StyleProp.SLOT_SIZE to "20", StyleProp.RADIUS to "2", StyleProp.BACKGROUND to "#ffffff14",
        StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE, StyleProp.IMAGE to "", StyleProp.SMOOTH to "false"
    ))
    val inventory = listOf(frame(StyleProp.PADDING to "3", StyleProp.GAP to "1"), slots)

    /** Elements of other mods. Without changes there is no frame and no padding, so they look like their mod drew them. */
    val foreign = listOf(frame(StyleProp.PADDING to FOREIGN_PADDING.toString(), radius = "0", background = "#00000000"))

    val gear = listOf(frame(StyleProp.DIRECTION to "vertical", StyleProp.PADDING to "3", StyleProp.GAP to "1"), slots)

    val board = listOf(
        StylePart(FRAME, "Frame", linkedMapOf(
            StyleProp.WIDTH to "", StyleProp.FRAME_HEIGHT to "", StyleProp.MIN_WIDTH to "0", StyleProp.MIN_HEIGHT to "0",
            StyleProp.PADDING to "6", StyleProp.GAP to "2", StyleProp.RADIUS to "5",
            StyleProp.BACKGROUND to "#0e0e10d1", StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE,
            StyleProp.BORDER_SIDES to "false", StyleProp.BORDER_TOP to OUTLINE, StyleProp.BORDER_RIGHT to OUTLINE,
            StyleProp.BORDER_BOTTOM to OUTLINE, StyleProp.BORDER_LEFT to OUTLINE
        ).withGrowth().withImage()),
        StylePart(SECTIONS, "Sections", emptyMap()),
        StylePart(DISPLAY, "Display", linkedMapOf(
            StyleProp.SERVER_ICONS to ServerIcons.AUTO, StyleProp.COMPACT to "false",
            StyleProp.SEPARATORS to "off", StyleProp.TRIM_EDGES to "true",
            StyleProp.HIDE_TAB to "false", StyleProp.HIDE_CHAT to "false", StyleProp.HIDE_DEBUG to "false",
            StyleProp.OUTSIDE_SKYBLOCK to "false", StyleProp.EVERY_TICK to "false", StyleProp.CLICK_ACTIONS to "true"
        ))
    )

    /**
     * The style part of one section, or of all sections when [section] is null. A section without own values shows the ones of the [ROWS]
     * part, which are given as [all].
     */
    fun sectionPart(section: Section?, all: Map<String, String>): StylePart {
        if (section == null) return StylePart(ROWS, "All sections", linkedMapOf(
            StyleProp.FONT to FONT, StyleProp.COLOR to "", StyleProp.SIZE to "9", StyleProp.SHADOW to "false", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR, StyleProp.ALIGN to "left"
        ))
        val align = if (section == Section.TITLE) "center" else all[StyleProp.ALIGN.key] ?: "left"
        return StylePart(section.part, section.title, linkedMapOf(
            StyleProp.FONT to (all[StyleProp.FONT.key] ?: FONT),
            StyleProp.COLOR to (all[StyleProp.COLOR.key] ?: section.color), StyleProp.SIZE to (all[StyleProp.SIZE.key] ?: "9"),
            StyleProp.SHADOW to (all[StyleProp.SHADOW.key] ?: "false"),
            StyleProp.TEXT_EDGE to (all[StyleProp.TEXT_EDGE.key] ?: StyleProp.EDGE_COLOR), StyleProp.ALIGN to align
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

    fun shade(argb: Int): Int {
        fun channel(shift: Int) = (argb ushr shift and 255) * 11 / 20 shl shift
        return argb and -0x1000000 or channel(16) or channel(8) or channel(0)
    }

    /** The tab almost every element starts with. The properties of [own] come first in it, an [align] comes after the outline. With [grows] the user can choose the side that stays in place. */
    fun frame(
        vararg own: Pair<StyleProp, String>,
        radius: String = "4",
        background: String = PANEL,
        align: String? = null,
        key: String = FRAME,
        title: String = "Frame",
        titles: Map<StyleProp, String> = emptyMap(),
        grows: Boolean = false
    ) = StylePart(key, title, linkedMapOf(
        *own, StyleProp.RADIUS to radius, StyleProp.BACKGROUND to background, StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to OUTLINE
    ).apply {
        if (align != null) put(StyleProp.ALIGN, align)
        if (grows) withGrowth()
    }.withImage(), titles)

    private fun statParts(extra: Pair<StyleProp, String>?) = listOf(
        frame(StyleProp.WIDTH to "90", StyleProp.FRAME_HEIGHT to "", StyleProp.PADDING to "3", StyleProp.GAP to "2", align = "center"),
        StylePart(VALUE, "Value", linkedMapOf(StyleProp.FONT to FONT, StyleProp.COLOR to "", StyleProp.SIZE to "8", StyleProp.SHADOW to "false", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR)),
        StylePart(NAME, "Name", linkedMapOf(
            StyleProp.LABEL to "text", StyleProp.ICON_SIZE to ICON_SIZE.toString(), StyleProp.TEXT_ALIGN to "center", StyleProp.ICON_OUTLINE to "false",
            StyleProp.FONT to FONT, StyleProp.COLOR to "#dbdee1ff", StyleProp.SIZE to "7", StyleProp.SHADOW to "false", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR
        )),
        bar(TRACK_WIDTH, "", extra)
    )

    /** [extra] adds one stat specific color, the overflow fill of Mana or the absorption of Health. */
    fun bar(width: Int, fill: String, extra: Pair<StyleProp, String>? = null) = StylePart(BAR, "Bar", linkedMapOf(
        StyleProp.WIDTH to width.toString(), StyleProp.HEIGHT to "5", StyleProp.RADIUS to "2",
        StyleProp.BACKGROUND to TRACK_COLOR, StyleProp.FILL_MODE to "solid", StyleProp.FILL to fill, StyleProp.FILL_END to "",
        StyleProp.RING_WIDTH to "0", StyleProp.RING_COLOR to OUTLINE, StyleProp.DROP to "0", StyleProp.DROP_COLOR to "#00000099"
    ).also {
        if (extra != null) it[extra.first] = extra.second
        it[StyleProp.FILL_IMAGE] = ""
        it[StyleProp.TRACK_IMAGE] = ""
        it[StyleProp.SMOOTH] = "false"
    })
}
