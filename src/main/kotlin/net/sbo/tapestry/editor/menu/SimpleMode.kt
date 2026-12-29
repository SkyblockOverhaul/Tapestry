package net.sbo.tapestry.editor.menu

import java.util.EnumSet
import net.sbo.tapestry.api.style.StyleProp

/**
 * Simple mode leaves only the rows that change a look at first sight: colors, fonts, sizes, corners, outline and images.
 * It hides the fine tuning listed here and every row whose condition is not met. Hidden values keep working.
 */
internal object SimpleMode {
    private val advanced = EnumSet.of(
        StyleProp.PADDING, StyleProp.GAP, StyleProp.FRAME_WIDTH, StyleProp.FRAME_HEIGHT, StyleProp.MIN_WIDTH, StyleProp.MIN_HEIGHT, StyleProp.ALIGN, StyleProp.TEXT_ALIGN,
        StyleProp.GROW_X, StyleProp.GROW_Y,
        StyleProp.BORDER_SIDES, StyleProp.BORDER_TOP, StyleProp.BORDER_RIGHT, StyleProp.BORDER_BOTTOM, StyleProp.BORDER_LEFT,
        StyleProp.BORDER_TOP_LEFT, StyleProp.BORDER_TOP_RIGHT, StyleProp.BORDER_BOTTOM_LEFT, StyleProp.BORDER_BOTTOM_RIGHT, StyleProp.IMAGE_ALPHA,
        StyleProp.ALPHA_TEXT, StyleProp.TITLE_OUTSIDE, StyleProp.JERRY_GUEST,
        StyleProp.DROP, StyleProp.DROP_COLOR, StyleProp.FRAME_SHADOW_COLOR, StyleProp.ICON_OUTLINE, StyleProp.DETAIL_COLOR,
        StyleProp.IMAGE_X, StyleProp.IMAGE_Y, StyleProp.SLICE, StyleProp.EDGE, StyleProp.SLICE_FILL, StyleProp.SMOOTH,
        StyleProp.FILL_IMAGE, StyleProp.TRACK_IMAGE, StyleProp.OVERFLOW_FILL, StyleProp.ABSORB_FILL,
        StyleProp.HEART_ROW, StyleProp.HEART_GAP, StyleProp.PULSE, StyleProp.FLASH,
        StyleProp.TRIM_EDGES, StyleProp.HIDE_CHAT, StyleProp.HIDE_DEBUG, StyleProp.OUTSIDE_SKYBLOCK, StyleProp.EVERY_TICK, StyleProp.CLICK_ACTIONS,
        StyleProp.HIDE_DUNGEON, StyleProp.HIDE_OUTSIDE_SLAYER, StyleProp.SORT_EVENTS, StyleProp.MARK_UNKNOWN, StyleProp.PIGGY_LABEL,
        StyleProp.TAB_BALANCE, StyleProp.DATE_ORDER, StyleProp.SPLIT_VALUES, StyleProp.TAB_FOOTER,
        StyleProp.INDENT, StyleProp.TIME_MINUTES, StyleProp.GEMS_AREA, StyleProp.ARROW_COLOR, StyleProp.ARROW_PERCENT, StyleProp.FOXY_EVENT, StyleProp.PERK_COUNT,
        StyleProp.EVENT_PREFIX, StyleProp.EVENT_DUNGEON, StyleProp.EVENT_POWDER, StyleProp.TOGETHER, StyleProp.FLIGHT_LETTERS, StyleProp.HIDE_ZERO
    )

    fun hides(prop: StyleProp) = prop in advanced
}
