package net.sbo.tapestry.spotify.view

import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.style.withGrowth
import net.sbo.tapestry.style.withImage

/** The style parts of the Spotify element. The defaults mirror skyblock.css. */
internal object SpotifyLooks {
    const val COVER = "cover"
    const val LABEL = "label"
    const val SONG = "song"
    const val ARTIST = "artist"
    const val TIME = "time"
    const val BUTTONS = "buttons"
    const val VOLUME = "volume"
    const val WIDTH = 170
    const val GAP = 6
    const val COVER_SIZE = 36
    const val BUTTON_SIZE = 9
    const val VOLUME_SIZE = 11
    const val EMPTY = "#ffffff2e"
    const val FILL = "#f2f3f5ff"
    const val LABEL_COLOR = "#9a9ea6ff"
    const val LABEL_TEXT = "NOW PLAYING"
    private val shown = mapOf(StyleProp.MUSIC_LINE to "Show")

    val parts = listOf(
        StylePart(Looks.FRAME, "Frame", linkedMapOf(
            StyleProp.BOX_WIDTH to WIDTH.toString(), StyleProp.FRAME_HEIGHT to "", StyleProp.PADDING to "5", StyleProp.GAP to GAP.toString(), StyleProp.ALIGN to "left",
            StyleProp.RADIUS to "4", StyleProp.BACKGROUND to Looks.PANEL, StyleProp.BLUR to "false", StyleProp.COVER_GROUND to "false",
            StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to Looks.OUTLINE, StyleProp.FRAME_SHADOW to "0", StyleProp.FRAME_SHADOW_COLOR to Looks.SHADE
        ).withGrowth().withImage()),
        StylePart(COVER, "Cover", linkedMapOf(
            StyleProp.COVER_PLACE to "left", StyleProp.COVER_SIZE to COVER_SIZE.toString(), StyleProp.RADIUS to "3", StyleProp.COVER_GRAY to "false",
            StyleProp.BORDER_WIDTH to "0", StyleProp.BORDER_COLOR to Looks.OUTLINE
        )),
        StylePart(LABEL, "Label", linkedMapOf(
            StyleProp.MUSIC_LINE to "true", StyleProp.PREFIX to "", StyleProp.MUSIC_BARS to "true", StyleProp.FONT to Looks.FONT,
            StyleProp.SIZE to "6", StyleProp.COLOR to LABEL_COLOR, StyleProp.SHADOW to "false", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR
        ), shown + (StyleProp.PREFIX to "Text")),
        StylePart(SONG, "Song", linkedMapOf(
            StyleProp.MUSIC_LONG to "cut", StyleProp.FONT to Looks.FONT, StyleProp.SIZE to "10", StyleProp.COLOR to "#f2f3f5ff", StyleProp.SHADOW to "false", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR
        )),
        StylePart(ARTIST, "Artist", linkedMapOf(
            StyleProp.MUSIC_LINE to "true", StyleProp.MUSIC_ALBUM to "false", StyleProp.MUSIC_LONG to "cut", StyleProp.FONT to Looks.FONT,
            StyleProp.SIZE to "8", StyleProp.COLOR to "#bdb8aeff", StyleProp.SHADOW to "false", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR
        ), shown),
        StylePart(Looks.BAR, "Bar", linkedMapOf(
            StyleProp.MUSIC_LINE to "true", StyleProp.HEIGHT to "2", StyleProp.RADIUS to "1", StyleProp.BACKGROUND to EMPTY,
            StyleProp.FILL_MODE to "solid", StyleProp.FILL to FILL, StyleProp.FILL_END to "",
            StyleProp.RING_WIDTH to "0", StyleProp.RING_COLOR to Looks.OUTLINE, StyleProp.DROP to "0", StyleProp.DROP_COLOR to "#00000099"
        ), shown + (StyleProp.BACKGROUND to "Empty")),
        StylePart(TIME, "Time", linkedMapOf(
            StyleProp.MUSIC_TIME to "off", StyleProp.FONT to Looks.FONT, StyleProp.SIZE to "6", StyleProp.COLOR to LABEL_COLOR, StyleProp.SHADOW to "false", StyleProp.TEXT_EDGE to StyleProp.EDGE_COLOR
        )),
        StylePart(BUTTONS, "Buttons", linkedMapOf(
            StyleProp.MUSIC_BUTTONS to "chat", StyleProp.ICON_SIZE to BUTTON_SIZE.toString(), StyleProp.COLOR to "#f2f3f5ff"
        ), mapOf(StyleProp.COLOR to "Color")),
        StylePart(VOLUME, "Volume", linkedMapOf(
            StyleProp.MUSIC_VOLUME to "chat", StyleProp.VOLUME_LOOK to "knob", StyleProp.VOLUME_SIZE to VOLUME_SIZE.toString(),
            StyleProp.FILL to FILL, StyleProp.BACKGROUND to Looks.OUTLINE, StyleProp.COLOR to "#f2f3f5ff"
        ), mapOf(StyleProp.FILL to "Level", StyleProp.BACKGROUND to "Empty", StyleProp.COLOR to "Icon")),
        StylePart(Looks.DISPLAY, "Display", linkedMapOf(
            StyleProp.MUSIC_STAY to "0", StyleProp.MUSIC_PAUSED to "show", StyleProp.MUSIC_SWAP to "fade", StyleProp.MUSIC_IN to "fade",
            StyleProp.MUSIC_OUT to "fade"
        ))
    )
}
