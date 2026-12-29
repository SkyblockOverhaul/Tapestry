package net.sbo.tapestry.skyblock.tablist

import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.ServerIcons
import net.sbo.tapestry.skyblock.tablist.content.TabContent
import net.sbo.tapestry.style.Looks

/** The style parts of the custom tab list with their defaults. The defaults mirror skyblock.css. */
internal object TabListStyle {
    const val CARDS = "cards"
    const val WIDGETS = "widgets"
    private const val WIDGET = "widget."
    private const val PANEL = "#0e0e10d1"
    private const val CARD_COLOR = "#ffffff0d"
    const val SELF = "#7fc4d633"
    const val DEFAULT_ROWS = 22
    const val DEFAULT_HEAD = 8
    const val DEFAULT_GAP = 5
    const val DEFAULT_PER_ROW = 4

    /** The most names Hypixel sends for a lobby. At this value everyone it names shows. */
    const val DEFAULT_LIMIT = 38

    private val peopleTitles = mapOf(StyleProp.ICON_SIZE to "Head size", StyleProp.COLOR to "Names")
    val people = StylePart(TabContent.PLAYERS, "Players", linkedMapOf(
        StyleProp.DIRECTION to "vertical", StyleProp.TAB_PER_ROW to DEFAULT_PER_ROW.toString(), StyleProp.TAB_LIMIT to DEFAULT_LIMIT.toString(),
        StyleProp.TAB_SORT to "server", StyleProp.SELF_TOP to "true",
        StyleProp.TAB_HEADS to "true", StyleProp.ICON_SIZE to DEFAULT_HEAD.toString(), StyleProp.TAB_LEVEL to "true", StyleProp.SELF_COLOR to SELF, StyleProp.TITLE_COLOR to "", StyleProp.COLOR to "",
        StyleProp.FONT to Looks.FONT, StyleProp.SIZE to "8", StyleProp.SHADOW to "false", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR
    ), peopleTitles)

    val parts = listOf(
        Looks.frame(
            StyleProp.DIRECTION to "vertical", StyleProp.TAB_PER_ROW to DEFAULT_PER_ROW.toString(), StyleProp.TAB_ROWS to DEFAULT_ROWS.toString(),
            StyleProp.PADDING to "6", StyleProp.GAP to DEFAULT_GAP.toString(),
            radius = "6", background = PANEL, titles = mapOf(StyleProp.DIRECTION to "Cards in a"), blurs = true
        ),
        Looks.frame(
            StyleProp.MIN_WIDTH to "90", StyleProp.PADDING to "4", StyleProp.GAP to "1",
            background = CARD_COLOR, key = CARDS, title = "Cards", titles = mapOf(StyleProp.GAP to "Line spacing")
        ),
        people,
        StylePart(Looks.SECTIONS, "Widgets", emptyMap()),
        StylePart(Looks.DISPLAY, "Display", linkedMapOf(
            StyleProp.SERVER_ICONS to ServerIcons.AUTO, StyleProp.TAB_HEADER to "false", StyleProp.TAB_FOOTER to "false", StyleProp.TAB_KEEP to "false"
        ))
    )

    fun part(key: String) = if (key == TabContent.PLAYERS) people.key else WIDGET + key

    /** The widget behind a part, or null for all of them. */
    fun keyOf(part: String) = if (part == WIDGETS) null else part.removePrefix(WIDGET)

    fun isWidget(part: String) = part == WIDGETS || part.startsWith(WIDGET)

    /** A null [key] is All widgets. A widget without own values shows those. An unset color shows what the server sends, so the swatch matches. */
    fun widgetPart(key: String?, all: Map<String, String>, color: (StyleProp) -> String): StylePart {
        if (key == TabContent.PLAYERS) return StylePart(people.key, people.title, LinkedHashMap(people.defaults).apply {
            this[StyleProp.TITLE_COLOR] = color(StyleProp.TITLE_COLOR)
            this[StyleProp.COLOR] = color(StyleProp.COLOR)
        }, peopleTitles)
        fun shared(prop: StyleProp, fallback: String) = prop to (all[prop.key].takeIf { key != null } ?: fallback)
        return StylePart(if (key == null) WIDGETS else WIDGET + key, if (key == null) "All widgets" else TabContent.title(key), linkedMapOf(
            shared(StyleProp.DIRECTION, "vertical"), shared(StyleProp.TAB_PER_ROW, DEFAULT_PER_ROW.toString()),
            shared(StyleProp.TITLE_COLOR, color(StyleProp.TITLE_COLOR)), shared(StyleProp.COLOR, color(StyleProp.COLOR)),
            shared(StyleProp.VALUE_COLOR, color(StyleProp.VALUE_COLOR)),
            shared(StyleProp.FONT, Looks.FONT), shared(StyleProp.SIZE, "8"), shared(StyleProp.SHADOW, "false"), shared(StyleProp.TEXT_EDGE, StyleProp.EDGE_COLOR), shared(StyleProp.SPLIT_VALUES, "true")
        ))
    }
}
