package net.sbo.tapestry.editor.menu

import java.util.EnumSet
import net.sbo.tapestry.api.style.StyleProp

/**
 * Simple mode leaves only the rows that change a look at first sight: colors, fonts, sizes, corners, outline and images.
 * It hides the fine tuning listed here and every row whose condition is not met. Hidden values keep working.
 */
internal object SimpleMode {
    private val advanced = EnumSet.of(
        StyleProp.PADDING, StyleProp.GAP, StyleProp.FRAME_HEIGHT, StyleProp.MIN_WIDTH, StyleProp.MIN_HEIGHT, StyleProp.ALIGN, StyleProp.TEXT_ALIGN,
        StyleProp.BORDER_SIDES, StyleProp.BORDER_TOP, StyleProp.BORDER_RIGHT, StyleProp.BORDER_BOTTOM, StyleProp.BORDER_LEFT,
        StyleProp.RING_WIDTH, StyleProp.RING_COLOR, StyleProp.DROP, StyleProp.DROP_COLOR, StyleProp.ICON_OUTLINE, StyleProp.DETAIL_COLOR,
        StyleProp.IMAGE_X, StyleProp.IMAGE_Y, StyleProp.SLICE, StyleProp.EDGE, StyleProp.SLICE_FILL, StyleProp.SMOOTH,
        StyleProp.FILL_IMAGE, StyleProp.TRACK_IMAGE, StyleProp.OVERFLOW_FILL, StyleProp.ABSORB_FILL,
        StyleProp.HEART_ROW, StyleProp.HEART_GAP, StyleProp.PULSE, StyleProp.FLASH,
        StyleProp.TRIM_EDGES, StyleProp.HIDE_CHAT, StyleProp.HIDE_DEBUG, StyleProp.OUTSIDE_SKYBLOCK, StyleProp.EVERY_TICK, StyleProp.CLICK_ACTIONS,
        StyleProp.HIDE_DUNGEON, StyleProp.HIDE_OUTSIDE_SLAYER, StyleProp.SORT_EVENTS, StyleProp.MARK_UNKNOWN, StyleProp.PIGGY_LABEL,
        StyleProp.TAB_BALANCE, StyleProp.DATE_ORDER, StyleProp.SPLIT_VALUES, StyleProp.TAB_FOOTER
    )

    fun hides(prop: StyleProp) = prop in advanced
}
