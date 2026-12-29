package net.sbo.tapestry.skyblock.pet.view

import kotlin.math.roundToInt
import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.pet.data.PetCatalog
import net.sbo.tapestry.skyblock.pet.data.PetTier
import net.sbo.tapestry.style.Looks

/** The style parts of the pet element. The defaults mirror skyblock.css. An empty color follows the rarity. */
internal object PetLooks {
    const val ICON = "petIcon"
    const val RING = "petRing"
    const val NAME = "petName"
    const val LEVEL = "petLevel"
    const val ITEM = "petItem"
    const val XP = "petXp"
    const val SHARED = "petShared"
    const val ICON_SIZE = 24
    const val SHARED_SIZE = 16
    const val THICKNESS = 2
    const val GAP = 4
    const val BAR_WIDTH = 90
    const val EMPTY = "#ffffff26"

    /** The color of a missing item, which has no rarity to follow. */
    const val MUTED = "#a7abb2ff"
    private const val NO_ITEM = "\u00a77No pet item"
    private const val LEVEL_COLOR = "#f2f3f5ff"
    private const val LEVEL_SCALE = 0.9f

    /** The opacity of the circle in the color of the rarity. */
    private const val DISC_ALPHA = "38"
    private const val NAME_SIZE = 9
    private val shown = mapOf(StyleProp.MUSIC_LINE to "Show")

    fun overflowXp(style: ElementStyle) = style[XP]?.get(StyleProp.PET_OVERFLOW.key) == "true"

    /** Showing overflow XP also counts levels unless the player explicitly disabled them. */
    fun overflowLevels(style: ElementStyle) = style[LEVEL]?.get(StyleProp.PET_ENDLESS.key)?.let { it == "true" } ?: overflowXp(style)

    /** The level looks like the name until it gets own values, only a bit smaller. Null for a property that does not follow. */
    fun levelBase(prop: StyleProp, style: ElementStyle): String? {
        val name = style[NAME]?.get(prop.key)
        return when (prop) {
            StyleProp.FONT, StyleProp.SHADOW, StyleProp.TEXT_EDGE -> name
            StyleProp.SIZE -> name?.toIntOrNull()?.let { (it * LEVEL_SCALE).roundToInt().coerceIn(prop.min, prop.max).toString() }
            else -> null
        }
    }

    fun levelCss(style: ElementStyle): String {
        val own = style[LEVEL].orEmpty()
        val base = listOf(StyleProp.FONT, StyleProp.SIZE, StyleProp.SHADOW, StyleProp.TEXT_EDGE).mapNotNull { prop -> levelBase(prop, style)?.let { prop.key to it } }
        return StyleProp.css(base.toMap() + own)
    }

    /** The name of the held item with its color code. Without an item it is null, or a text that keeps the line when [keep] is on. */
    fun held(item: String?, keep: Boolean): String? = if (item == null) NO_ITEM.takeIf { keep } else PetCatalog.item(item)?.name

    fun disc(tier: PetTier) = tier.color.dropLast(2) + DISC_ALPHA

    val parts = listOf(
        Looks.frame(StyleProp.FRAME_WIDTH to "", StyleProp.FRAME_HEIGHT to "", StyleProp.PADDING to "5", StyleProp.GAP to GAP.toString(), align = "left", grows = true, blurs = true),
        StylePart(ICON, "Icon", linkedMapOf(
            StyleProp.COVER_PLACE to "left", StyleProp.COVER_SIZE to ICON_SIZE.toString(), StyleProp.PET_DISC to "false", StyleProp.PET_DISC_COLOR to "",
            StyleProp.PET_BADGE to "false"
        )),
        StylePart(RING, "Ring", linkedMapOf(
            StyleProp.MUSIC_LINE to "false", StyleProp.RING_WIDTH to THICKNESS.toString(), StyleProp.FILL to "", StyleProp.BACKGROUND to EMPTY
        ), shown + (StyleProp.RING_WIDTH to "Thickness") + (StyleProp.BACKGROUND to "Empty")),
        StylePart(NAME, "Name", linkedMapOf(
            StyleProp.PET_STAR to "true", StyleProp.FONT to Looks.FONT, StyleProp.COLOR to "", StyleProp.SIZE to NAME_SIZE.toString(),
            StyleProp.SHADOW to "true", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR
        )),
        StylePart(LEVEL, "Level", linkedMapOf(
            StyleProp.MUSIC_LINE to "true", StyleProp.PET_ENDLESS to "false", StyleProp.PET_LEVEL_TEXT to "short", StyleProp.PET_LEVEL_PLACE to "right",
            StyleProp.FONT to Looks.FONT, StyleProp.COLOR to LEVEL_COLOR, StyleProp.SIZE to (NAME_SIZE * LEVEL_SCALE).roundToInt().toString(),
            StyleProp.SHADOW to "true", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR
        ), shown),
        StylePart(ITEM, "Held item", linkedMapOf(
            StyleProp.MUSIC_LINE to "true", StyleProp.PET_NO_ITEM to "false", StyleProp.FONT to Looks.FONT, StyleProp.COLOR to "#e8e9ecff", StyleProp.SIZE to "8", StyleProp.SHADOW to "true", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR
        ), shown),
        StylePart(XP, "XP", linkedMapOf(
            StyleProp.MUSIC_LINE to "true", StyleProp.PET_PERCENT to "true", StyleProp.PET_TOTAL to "false", StyleProp.PET_OVERFLOW to "false",
            StyleProp.PET_NUMBERS to "auto", StyleProp.FONT to Looks.FONT, StyleProp.COLOR to "#d7dbe2ff", StyleProp.SIZE to "8", StyleProp.SHADOW to "true", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR
        ), shown),
        StylePart(Looks.BAR, "Bar", linkedMapOf(
            StyleProp.MUSIC_LINE to "true", StyleProp.WIDTH to BAR_WIDTH.toString(), StyleProp.HEIGHT to "2", StyleProp.RADIUS to "1", StyleProp.BACKGROUND to EMPTY,
            StyleProp.FILL_MODE to "solid", StyleProp.FILL to "", StyleProp.FILL_END to "",
            StyleProp.RING_WIDTH to "0", StyleProp.RING_COLOR to Looks.OUTLINE, StyleProp.DROP to "0", StyleProp.DROP_COLOR to "#00000099"
        ), shown + (StyleProp.BACKGROUND to "Empty")),
        StylePart(SHARED, "Exp Share", linkedMapOf(
            StyleProp.MUSIC_LINE to "false", StyleProp.ICON_SIZE to SHARED_SIZE.toString(), StyleProp.PET_IDLE to "false"
        ), shown),
        StylePart(Looks.DISPLAY, "Display", linkedMapOf(StyleProp.PET_GLIDE to "true", StyleProp.PET_HINT to "true"))
    )
}
