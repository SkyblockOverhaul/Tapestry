package net.sbo.tapestry.api.style

import net.sbo.tapestry.library.LibraryFiles
import net.sbo.tapestry.library.TextureLibrary
import net.sbo.tapestry.style.Rainbow

/**
 * Every property the Customize view can change. Values are stored as text, see [ElementStyle].
 * - Lengths are whole GUI pixels between [min] and [max], unless the entry names another unit.
 * - Colors are `#rrggbbaa`, or `~rrggbbaa` for a [Rainbow] of that tone.
 * - Toggles are `true` or `false`.
 * - A choice is one key of [choices].
 * - An image is a file name in the texture folder, see [TextureLibrary].
 *
 * An element offers properties through its [StylePart]s, which also name the defaults. [css] writes most of the look as inline CSS. Fills,
 * icons, the crosshair, the slots, the hearts, the tab list and all behavior emit no CSS, the element reads those values itself.
 *
 * @property key The name in the saved layout. It must never change.
 * @property requires The key of another property of the same part that has to be set first. Without [requiresValue] it has to be a length
 *   above zero or a set image.
 * @property requiresValue The value [requires] has to have, or several of them split by `|`.
 * @property hideOff True leaves the row out while the condition is unmet, false only disables it.
 */
enum class StyleProp(
    val key: String,
    val title: String,
    val kind: StyleKind,
    val min: Int = 0,
    val max: Int = 0,
    val choices: List<Pair<String, String>> = emptyList(),
    val requires: String? = null,
    val requiresValue: String? = null,
    val hideOff: Boolean = false
) {
    WIDTH("width", "Width", StyleKind.LENGTH, 20, 240),

    HEIGHT("height", "Height", StyleKind.LENGTH, 1, 24),

    /** The fixed width of a whole element with its content centered. Content wider than that is cut. */
    FRAME_WIDTH("frameWidth", "Width", StyleKind.LENGTH, 8, 480),

    /** The fixed height of a whole element with its content centered. Content taller than that is cut. */
    FRAME_HEIGHT("frameHeight", "Height", StyleKind.LENGTH, 8, 160),
    PADDING("padding", "Padding", StyleKind.LENGTH, 0, 20),
    GAP("gap", "Spacing", StyleKind.LENGTH, 0, 16),
    RADIUS("radius", "Corners", StyleKind.LENGTH, 0, 20),
    BACKGROUND("background", "Background", StyleKind.COLOR),
    /** The keys of the first two choices are those of the toggle this once was. */
    BLUR("blur", "Blur behind", StyleKind.CHOICE, choices = listOf("false" to "Off", "true" to "Blur", "glass" to "Glass")),

    /** The border of a frame. Unlike [RING_WIDTH] it is part of the box. */
    BORDER_WIDTH("borderWidth", "Outline", StyleKind.LENGTH, 0, 10),
    BORDER_COLOR("borderColor", "Outline color", StyleKind.COLOR, requires = "borderWidth"),

    /** The keys of the first two choices are those of the toggle this once was. */
    BORDER_SIDES("borderSides", "Outline style", StyleKind.CHOICE, requires = "borderWidth", hideOff = true, choices = listOf(
        "false" to "One color", "true" to "Per side", "corners" to "Per corner"
    )),
    BORDER_TOP("borderTop", "Top color", StyleKind.COLOR, requires = "borderSides", requiresValue = "true", hideOff = true),
    BORDER_RIGHT("borderRight", "Right color", StyleKind.COLOR, requires = "borderSides", requiresValue = "true", hideOff = true),
    BORDER_BOTTOM("borderBottom", "Bottom color", StyleKind.COLOR, requires = "borderSides", requiresValue = "true", hideOff = true),
    BORDER_LEFT("borderLeft", "Left color", StyleKind.COLOR, requires = "borderSides", requiresValue = "true", hideOff = true),
    BORDER_TOP_LEFT("borderTopLeft", "Top left", StyleKind.COLOR, requires = "borderSides", requiresValue = "corners", hideOff = true),
    BORDER_TOP_RIGHT("borderTopRight", "Top right", StyleKind.COLOR, requires = "borderSides", requiresValue = "corners", hideOff = true),
    BORDER_BOTTOM_LEFT("borderBottomLeft", "Bottom left", StyleKind.COLOR, requires = "borderSides", requiresValue = "corners", hideOff = true),
    BORDER_BOTTOM_RIGHT("borderBottomRight", "Bottom right", StyleKind.COLOR, requires = "borderSides", requiresValue = "corners", hideOff = true),

    /**
     * Draws an outline outside the box, so the content keeps its size. It is a border with a negative margin.
     * A ring as `box-shadow` left a see through line at a scaled HUD: the ring edge and the content edge both blend on the same pixel.
     */
    RING_WIDTH("ringWidth", "Outline", StyleKind.LENGTH, 0, 3),
    RING_COLOR("ringColor", "Outline color", StyleKind.COLOR, requires = "ringWidth"),

    DROP("drop", "Shadow", StyleKind.LENGTH, 0, 4),
    DROP_COLOR("dropColor", "Shadow color", StyleKind.COLOR, requires = "drop"),

    /** A soft shadow around a whole element. A bar has the hard [DROP] instead. */
    FRAME_SHADOW("frameShadow", "Shadow", StyleKind.LENGTH, 0, 16),
    FRAME_SHADOW_COLOR("frameShadowColor", "Shadow color", StyleKind.COLOR, requires = "frameShadow"),
    COLOR("color", "Text color", StyleKind.COLOR),

    VALUE_COLOR("valueColor", "Values", StyleKind.COLOR),

    /** No element offers it at the moment. */
    DETAIL_COLOR("detailColor", "Details", StyleKind.COLOR),

    FILL_MODE("fillMode", "Fill", StyleKind.CHOICE, choices = listOf("solid" to "Solid", "gradient" to "Gradient")),
    FILL("fill", "Color", StyleKind.COLOR),
    FILL_END("fillEnd", "Color to", StyleKind.COLOR, requires = "fillMode", requiresValue = "gradient"),

    OVERFLOW_FILL("overflowFill", "Overflow", StyleKind.COLOR),

    ABSORB_FILL("absorbFill", "Absorption", StyleKind.COLOR),
    SIZE("size", "Text size", StyleKind.LENGTH, 5, 16),
    ICON_SIZE("iconSize", "Icon size", StyleKind.LENGTH, 6, 24),

    TEXT_ALIGN("textAlign", "Text align", StyleKind.CHOICE, choices = listOf("top" to "Top", "center" to "Center", "bottom" to "Bottom")),

    /** A hard text shadow. It also gives an icon a hard shadow filter. */
    SHADOW("shadow", "Shadow", StyleKind.CHOICE, choices = listOf("false" to "Off", "true" to "On", "outline" to "Outline")),
    TEXT_EDGE("textEdge", "Outline color", StyleKind.COLOR, requires = "shadow", requiresValue = "outline", hideOff = true),

    ICON_OUTLINE("iconOutline", "Icon outline", StyleKind.TOGGLE),

    FONT("font", "Font", StyleKind.CHOICE, choices = listOf("inter" to "Inter", "minecraft" to "Minecraft")),
    ALIGN("align", "Align", StyleKind.CHOICE, choices = listOf("left" to "Left", "center" to "Center", "right" to "Right")),

    /** The side of the element that stays in place when its size changes. */
    GROW_X("growX", "Anchor X", StyleKind.CHOICE, choices = listOf("auto" to "Auto", "left" to "Left", "center" to "Center", "right" to "Right")),
    GROW_Y("growY", "Anchor Y", StyleKind.CHOICE, choices = listOf("auto" to "Auto", "top" to "Top", "center" to "Center", "bottom" to "Bottom")),

    LABEL("label", "Show as", StyleKind.CHOICE, choices = listOf("text" to "Text", "icon" to "Icon", "both" to "Both")),

    XP_LABEL("xpLabel", "Show", StyleKind.CHOICE, choices = listOf("off" to "Off", "icon" to "Icon", "percent" to "Percent", "both" to "Both")),
    SHOW_ICON("showIcon", "Show icon", StyleKind.TOGGLE),

    IMAGE("image", "Image", StyleKind.IMAGE),

    /**
     * Places [IMAGE]: stretched, fitted, filling, centered, tiled or as a 9-slice frame. A 9-slice cuts [SLICE] image px from every side
     * and draws them [EDGE] GUI px wide (the slice width while unset). [SLICE_FILL] also draws the middle.
     */
    IMAGE_MODE("imageMode", "Image fit", StyleKind.CHOICE, requires = "image", hideOff = true, choices = listOf(
        "stretch" to "Stretch", "fit" to "Fit", "fill" to "Fill", "center" to "Center", "tile" to "Tile", "slice" to "9-slice"
    )),

    IMAGE_ALPHA("imageAlpha", "Opacity", StyleKind.LENGTH, 5, 100, requires = "image", hideOff = true),

    /** Moves the image inside the frame in percent like `background-position`. 0 is the left edge and 100 the right edge. */
    IMAGE_X("imageX", "Position X", StyleKind.LENGTH, 0, 100, requires = "imageMode", requiresValue = "fit|fill|center|tile", hideOff = true),

    IMAGE_Y("imageY", "Position Y", StyleKind.LENGTH, 0, 100, requires = "imageMode", requiresValue = "fit|fill|center|tile", hideOff = true),

    SLICE("slice", "Slice", StyleKind.LENGTH, 1, 64, requires = "imageMode", requiresValue = "slice", hideOff = true),
    EDGE("edge", "Edge", StyleKind.LENGTH, 1, 32, requires = "imageMode", requiresValue = "slice", hideOff = true),
    SLICE_FILL("sliceFill", "Fill middle", StyleKind.TOGGLE, requires = "imageMode", requiresValue = "slice", hideOff = true),

    /** Lies over the fill of a bar. It spans the whole bar, so the fill reveals it. */
    FILL_IMAGE("fillImage", "Fill image", StyleKind.IMAGE),

    TRACK_IMAGE("trackImage", "Empty image", StyleKind.IMAGE),

    /** Samples every image of the part linearly. Off keeps pixel art sharp. It is usable once any image of the part is set. */
    SMOOTH("smooth", "Smooth", StyleKind.TOGGLE, hideOff = true),

    /** The shape of the custom crosshair. Everything up to [CROSS_IMAGE] styles it and emits no CSS, the crosshair builds its own pieces. */
    SHAPE("shape", "Shape", StyleKind.CHOICE, choices = listOf(
        "cross" to "Cross", "t" to "T", "circle" to "Circle", "dot" to "Dot", "image" to "Image"
    )),
    CROSS_COLOR("crossColor", "Color", StyleKind.COLOR, requires = "shape", requiresValue = "cross|t|circle|dot", hideOff = true),

    /** The length of one arm of the crosshair, counted from the end of [CROSS_GAP]. */
    ARM("arm", "Length", StyleKind.LENGTH, 1, 24, requires = "shape", requiresValue = "cross|t|circle", hideOff = true),
    THICKNESS("thickness", "Thickness", StyleKind.LENGTH, 1, 6, requires = "shape", requiresValue = "cross|t|circle|dot", hideOff = true),
    CROSS_GAP("crossGap", "Gap", StyleKind.LENGTH, 0, 12, requires = "shape", requiresValue = "cross|t", hideOff = true),
    DOT("dot", "Center dot", StyleKind.TOGGLE, requires = "shape", requiresValue = "cross|t|circle", hideOff = true),
    CROSS_OUTLINE("crossOutline", "Outline", StyleKind.LENGTH, 0, 3, requires = "shape", requiresValue = "cross|t|circle|dot", hideOff = true),
    CROSS_OUTLINE_COLOR("crossOutlineColor", "Outline color", StyleKind.COLOR, requires = "crossOutline", hideOff = true),
    CROSS_IMAGE("crossImage", "Image", StyleKind.IMAGE, requires = "shape", requiresValue = "image", hideOff = true),

    /** This, [SELECTED], [DIRECTION] and [OFFHAND] style the hotbar and other slots and emit no CSS either. */
    SLOT_SIZE("slotSize", "Slot size", StyleKind.LENGTH, 16, 32),

    SELECTED("selected", "Selected", StyleKind.COLOR),

    DIRECTION("direction", "Direction", StyleKind.CHOICE, choices = listOf("horizontal" to "Row", "vertical" to "Column")),

    OFFHAND("offhand", "Offhand", StyleKind.TOGGLE),

    /** Health as hearts. Everything up to [FLASH] styles them. Vector hearts are SVGs, pixel hearts the sprites of Minecraft. */
    HEART_STYLE("heartStyle", "Style", StyleKind.CHOICE, choices = listOf("vector" to "Vector", "pixel" to "Pixel")),

    HEART_COUNT("heartCount", "Hearts", StyleKind.LENGTH, 1, 40),

    HEART_ROW("heartRow", "Per row", StyleKind.LENGTH, 1, 20),
    HEART_SIZE("heartSize", "Size", StyleKind.LENGTH, 6, 18),

    /** The space between two hearts. At 0 they overlap by one pixel like in Minecraft. */
    HEART_GAP("heartGap", "Spacing", StyleKind.LENGTH, 0, 4),

    GOLDEN("golden", "Golden above max", StyleKind.TOGGLE),

    GOLDEN_PLACE("goldenPlace", "Golden place", StyleKind.CHOICE, choices = listOf("below" to "Below", "above" to "Above", "over" to "Over"),
        requires = "golden", requiresValue = "true", hideOff = true),

    PULSE("pulse", "Low health pulse", StyleKind.TOGGLE),

    FLASH("flash", "Damage flash", StyleKind.TOGGLE),

    /** Replaces the label in front of the colon, or stands in front of the experience level. Empty keeps the default. */
    PREFIX("prefix", "Label", StyleKind.TEXT),

    BOARD_LABEL("boardLabel", "Label place", StyleKind.CHOICE, choices = listOf("before" to "Before", "after" to "After", "off" to "Off")),
    LABEL_COLOR("labelColor", "Label color", StyleKind.COLOR),
    GAP_ABOVE("gapAbove", "Blank line above", StyleKind.TOGGLE),
    INDENT("indent", "Indent", StyleKind.TOGGLE),
    LOBBY_DATE("lobbyDate", "Show date", StyleKind.TOGGLE),
    SMOOTH_TIME("smoothTime", "Every minute", StyleKind.TOGGLE),
    TIME_MINUTES("timeMinutes", "Minutes", StyleKind.TOGGLE),
    BITS_TOTAL("bitsTotal", "With available", StyleKind.TOGGLE),
    BANK_LAYOUT("bankLayout", "Accounts", StyleKind.CHOICE, choices = listOf("coop" to "Co-op first", "personal" to "Own first", "sum" to "Sum")),
    GEMS_AREA("gemsArea", "Only in shop", StyleKind.TOGGLE),
    SHOW_MP("showMp", "Show amount", StyleKind.TOGGLE),
    ARROW_COLOR("arrowColor", "Color by amount", StyleKind.TOGGLE),
    ARROW_PERCENT("arrowPercent", "Percent", StyleKind.TOGGLE),
    POWDER_SHOW("powderShow", "Amount", StyleKind.CHOICE, choices = listOf("current" to "Now", "total" to "Total", "both" to "Both")),
    PET_DETAIL("petDetail", "Level below", StyleKind.TOGGLE),
    MAYOR_TIME("mayorTime", "Time left", StyleKind.TOGGLE),
    PERK_COUNT("perkCount", "Perk count", StyleKind.TOGGLE),
    MAYOR_BOTH("mayorBoth", "With minister", StyleKind.TOGGLE),
    JERRY_GUEST("jerryGuest", "Mayor of Jerry", StyleKind.TOGGLE),
    FOXY_EVENT("foxyEvent", "Name extra event", StyleKind.TOGGLE),
    PARTY_MAX("partyMax", "Members", StyleKind.LENGTH, 1, 30),
    PARTY_EVERYWHERE("partyEverywhere", "Everywhere", StyleKind.TOGGLE),
    SLAYER_SHOW_LEVEL("slayerShowLevel", "Show level", StyleKind.TOGGLE),
    STATS_ROW("statsRow", "Per line", StyleKind.LENGTH, 1, 6),
    HIDE_ZERO("hideZero", "Hide empty", StyleKind.TOGGLE),
    ALL_EVENTS("allEvents", "All at once", StyleKind.TOGGLE),
    EVENT_GAPS("eventGaps", "Lines between", StyleKind.TOGGLE),
    EVENT_TAB("eventTab", "From tab list", StyleKind.TOGGLE),
    EVENT_PREFIX("eventPrefix", "\"Event:\" label", StyleKind.TOGGLE, requires = "eventTab", requiresValue = "true", hideOff = true),
    EVENT_DUNGEON("eventDungeon", "Not in dungeons", StyleKind.TOGGLE, requires = "eventTab", requiresValue = "true", hideOff = true),
    EVENT_VOTES("eventVotes", "Votes", StyleKind.TOGGLE),
    EVENT_POWDER("eventPowder", "Powder lines", StyleKind.TOGGLE),
    TOGETHER("together", "Name \"Better Together\"", StyleKind.TOGGLE),
    FLIGHT_LETTERS("flightLetters", "Flight as 3h 5m", StyleKind.TOGGLE),

    COLORED_MONTH("coloredMonth", "Season color", StyleKind.TOGGLE),

    /** Leaves the purse out while the scoreboard shows a dungeon run. */
    HIDE_DUNGEON("hideDungeon", "Hide in runs", StyleKind.TOGGLE),

    HIDE_OUTSIDE_SLAYER("hideOutsideSlayer", "Only in slayer areas", StyleKind.TOGGLE),

    /** Sorts several event lines by importance. Off keeps the order of the server. */
    SORT_EVENTS("sortEvents", "Priority order", StyleKind.TOGGLE),

    /** Puts `[?]` in front of lines that no section claims. */
    MARK_UNKNOWN("markUnknown", "Mark unknown", StyleKind.TOGGLE),

    OUTSIDE_SKYBLOCK("outsideSkyblock", "Outside SkyBlock", StyleKind.TOGGLE),

    /** Reads the scoreboard every tick instead of only after a change. */
    EVERY_TICK("everyTick", "Update every tick", StyleKind.TOGGLE),

    /** A click on a scoreboard line runs its command while the chat is open. A click with Shift copies the line. */
    CLICK_ACTIONS("clickActions", "Click actions in chat", StyleKind.TOGGLE),

    PIGGY_LABEL("piggyLabel", "Piggy", StyleKind.CHOICE, choices = listOf("server" to "Auto", "purse" to "Purse")),

    /** Adds the balance from the player list when the scoreboard does not show it. */
    TAB_BALANCE("tabBalance", "From Tab", StyleKind.TOGGLE),

    PERKS("perks", "Perks", StyleKind.TOGGLE),

    SHOW_LEVEL("showLevel", "Level", StyleKind.TOGGLE),

    SHOW_LEADER("showLeader", "Leader", StyleKind.TOGGLE),

    /** Hides the scoreboard while the player list is open. The next two do the same for the chat and the F3 screen. */
    HIDE_TAB("hideTab", "Hide on Tab", StyleKind.TOGGLE),

    HIDE_CHAT("hideChat", "Hide in chat", StyleKind.TOGGLE),

    HIDE_DEBUG("hideDebug", "Hide on F3", StyleKind.TOGGLE),

    /** Which blank lines of the server stay: none, one between two groups or all of them. */
    SEPARATORS("separators", "Blank lines", StyleKind.CHOICE, choices = listOf("off" to "Off", "one" to "One", "all" to "All")),

    TRIM_EDGES("trimEdges", "Trim edges", StyleKind.TOGGLE, requires = "separators", requiresValue = "one|all", hideOff = true),
    MIN_WIDTH("minWidth", "Min width", StyleKind.LENGTH, 0, 240),
    MIN_HEIGHT("minHeight", "Min height", StyleKind.LENGTH, 0, 240),

    /** Replaces the title or the footer of the scoreboard. In the custom section it adds own lines, split by `|`. */
    CUSTOM_TEXT("customText", "Text", StyleKind.TEXT),

    /** Takes the place of [CUSTOM_TEXT] on the Alpha server. */
    ALPHA_TEXT("alphaText", "On Alpha", StyleKind.TEXT),
    TITLE_OUTSIDE("titleOutside", "Outside SkyBlock", StyleKind.TOGGLE),

    /** What the editor calls a free element. It does not show in the game. */
    ELEMENT_NAME("elementName", "Name", StyleKind.TEXT),

    COMPACT("compact", "Compact", StyleKind.TOGGLE),
    CLOCK_24("clock24", "24-hour clock", StyleKind.TOGGLE),

    /** Writes the date like the server, as day/month/year or as year-month-day. */
    DATE_ORDER("dateOrder", "Date", StyleKind.CHOICE, choices = listOf(
        "server" to "Like the server", "day" to "31/12/26", "year" to "26-12-31", "us" to "12/31/2026", "us-dash" to "12-31-2026", "uk" to "31/12/2026",
        "uk-dash" to "31-12-2026", "iso" to "2026-12-31", "ymd" to "2026/12/31", "long" to "31 December 2026", "short" to "31 Dec 2026",
        "us-long" to "December 31, 2026", "us-short" to "Dec 31, 2026"
    )),

    BOX_WIDTH("boxWidth", "Width", StyleKind.LENGTH, 1, 8192),

    BOX_HEIGHT("boxHeight", "Height", StyleKind.LENGTH, 1, 8192),

    /** How many lines fit in one column of the custom tab list. Everything up to [SELF_TOP] is for that list, which draws it itself. */
    TAB_ROWS("tabRows", "Max rows", StyleKind.LENGTH, 8, 60),

    TAB_HEADS("tabHeads", "Heads", StyleKind.TOGGLE),

    TAB_LEVEL("tabLevel", "Levels", StyleKind.TOGGLE),
    TAB_SORT("tabSort", "Sort by", StyleKind.CHOICE, choices = listOf("server" to "Server", "level" to "Level", "name" to "Name")),

    /** The background of the own row in the tab list, or the color of the own name in the chat. Invisible turns the second one off. */
    SELF_COLOR("selfColor", "Your row", StyleKind.COLOR),
    TITLE_COLOR("titleColor", "Title", StyleKind.COLOR),

    SPLIT_VALUES("splitValues", "Values right", StyleKind.TOGGLE),

    TAB_HEADER("tabHeader", "Header", StyleKind.TOGGLE),

    TAB_FOOTER("tabFooter", "Footer", StyleKind.TOGGLE),

    /** One press of the key keeps the list open until the next press. */
    TAB_KEEP("tabKeep", "Stay open", StyleKind.TOGGLE),

    TAB_PER_ROW("tabPerRow", "Per row", StyleKind.LENGTH, 1, 12, requires = "direction", requiresValue = "horizontal", hideOff = true),

    /** Hypixel names 38 players at most, so more would change nothing. */
    TAB_LIMIT("tabLimit", "Max players", StyleKind.LENGTH, 1, 38),

    SELF_TOP("selfTop", "You on top", StyleKind.TOGGLE),

    /** Chooses between own icons and those of the Hypixel resource pack. Auto takes the ones that fit the font. */
    SERVER_ICONS("serverIcons", "Icons", StyleKind.CHOICE, choices = listOf("auto" to "Auto", "vector" to "Vector", "pixel" to "Pixel")),

    /** Keeps the colors of Hypixel inside of a scoreboard line. Off gives every section one color. */
    SERVER_COLORS("serverColors", "Mixed colors", StyleKind.TOGGLE),

    /** Gives every value of the line with several values the color of its own section. */
    STATS_COLORS("statsColors", "Own colors", StyleKind.TOGGLE),

    /** Shows the last known value where the server does not send it. */
    KEEP_VALUE("keepValue", "Show everywhere", StyleKind.TOGGLE),

    /** One background behind the whole chat or one per line. Everything up to [CHAT_RIGHT_CLICK] shapes the custom chat. */
    CHAT_BOX("chatBox", "Box", StyleKind.CHOICE, choices = listOf("panel" to "One panel", "lines" to "Per line")),

    /** Minecraft stops at 320. A larger number makes the custom chat wider, below that its own option counts. */
    CHAT_WIDTH("chatWidth", "Width", StyleKind.LENGTH, 320, 1000),

    CHAT_FIT("chatFit", "Fit to text", StyleKind.TOGGLE),

    CHAT_INPUT("chatInput", "Own look", StyleKind.TOGGLE),
    CHAT_INPUT_WIDTH("chatInputWidth", "Width", StyleKind.CHOICE, choices = listOf("chat" to "Like chat", "full" to "Full screen")),

    CHAT_REPEATS("chatStack", "Repeats", StyleKind.CHOICE, choices = listOf("off" to "Show all", "stack" to "Stack (2x)")),

    /** How many lines the chat keeps. Minecraft keeps 100. */
    CHAT_HISTORY("chatHistory", "Max lines", StyleKind.LENGTH, 100, 5000),

    CHAT_ANIMATION("chatAnimation", "Animation", StyleKind.CHOICE, choices = listOf("off" to "Off", "fade" to "Fade", "slide" to "Slide")),

    CHAT_SEARCH("chatSearch", "Search", StyleKind.TOGGLE),

    CHAT_RIGHT_CLICK("chatRightClick", "Right click", StyleKind.CHOICE, choices = listOf("off" to "Nothing", "copy" to "Copies")),

    /** Colors names like Twitch or all in [NAME_COLOR]. Everything up to [TWITCH_OUT_TIME] shapes the messages of the Twitch frame. */
    TWITCH_NAMES("twitchNames", "Name colors", StyleKind.CHOICE, choices = listOf("twitch" to "From Twitch", "one" to "One color")),
    NAME_COLOR("nameColor", "Names", StyleKind.COLOR, requires = "twitchNames", requiresValue = "one", hideOff = true),
    TWITCH_BADGES("twitchBadges", "Badges", StyleKind.TOGGLE),
    TWITCH_EMOTES("twitchEmotes", "Emotes", StyleKind.TOGGLE),

    /** How messages from the other channels of a shared chat stand out. */
    TWITCH_SHARED("twitchShared", "Shared chat", StyleKind.CHOICE, choices = listOf(
        "off" to "Off", "picture" to "Picture", "name" to "Name", "both" to "Both"
    )),
    GUEST_COLOR("guestColor", "Guest color", StyleKind.COLOR, requires = "twitchShared", requiresValue = "picture|name|both", hideOff = true),

    TWITCH_IN("twitchIn", "Appear", StyleKind.CHOICE, choices = listOf("off" to "Off", "fade" to "Fade", "rise" to "Rise", "slide" to "Slide", "pop" to "Pop")),

    /** The seconds after which a message is gone, 0 for never. */
    TWITCH_FADE("twitchFade", "Hide after", StyleKind.CHOICE, choices = listOf(
        "0" to "Never", "10" to "10 s", "30" to "30 s", "60" to "1 min", "300" to "5 min"
    )),

    TWITCH_OUT("twitchOut", "Disappear", StyleKind.CHOICE, requires = "twitchFade", requiresValue = "10|30|60|300", hideOff = true, choices = listOf(
        "off" to "Off", "fade" to "Fade", "slide" to "Slide", "shrink" to "Shrink"
    )),

    /** The seconds a message takes to go away. They are the last part of [TWITCH_FADE]. */
    TWITCH_OUT_TIME("twitchOutTime", "Fade time", StyleKind.LENGTH, 1, 15, requires = "twitchOut", requiresValue = "fade|slide|shrink", hideOff = true),

    /** Where the cover of a song lies. Everything from here on shapes the Spotify element. */
    COVER_PLACE("coverPlace", "Place", StyleKind.CHOICE, choices = listOf("left" to "Left", "right" to "Right", "top" to "Top", "off" to "Off")),
    COVER_SIZE("coverSize", "Size", StyleKind.LENGTH, 8, 160, requires = "coverPlace", requiresValue = "left|right|top", hideOff = true),
    COVER_GRAY("coverGray", "Gray", StyleKind.TOGGLE, requires = "coverPlace", requiresValue = "left|right|top", hideOff = true),
    COVER_GROUND("coverGround", "Cover behind", StyleKind.TOGGLE),

    /** Shows the label, the artist or the bar. */
    MUSIC_LINE("musicLine", "Show", StyleKind.TOGGLE),
    MUSIC_BARS("musicBars", "Moving bars", StyleKind.TOGGLE),
    MUSIC_ALBUM("musicAlbum", "With album", StyleKind.TOGGLE),
    MUSIC_LONG("musicLong", "Long text", StyleKind.CHOICE, choices = listOf("cut" to "Cut off", "scroll" to "Scroll")),
    MUSIC_TIME("musicTime", "Show", StyleKind.CHOICE, choices = listOf("off" to "Off", "both" to "Both", "played" to "Played", "left" to "Left")),
    MUSIC_BUTTONS("musicButtons", "Show", StyleKind.CHOICE, choices = listOf("off" to "Off", "chat" to "In open chat", "always" to "Always")),

    MUSIC_VOLUME("musicVolume", "Show", StyleKind.CHOICE, choices = listOf("off" to "Off", "chat" to "In open chat", "always" to "Always")),
    VOLUME_LOOK("volumeLook", "Look", StyleKind.CHOICE, choices = listOf("knob" to "Knob", "bar" to "Bar"), requires = "musicVolume", requiresValue = "chat|always", hideOff = true),
    VOLUME_SIZE("volumeSize", "Size", StyleKind.LENGTH, 7, 40, requires = "musicVolume", requiresValue = "chat|always", hideOff = true),

    /** The seconds the element shows after a new song or a key, 0 for always. */
    MUSIC_STAY("musicStay", "Show for", StyleKind.CHOICE, choices = listOf("0" to "Always", "5" to "5 s", "10" to "10 s", "30" to "30 s")),
    MUSIC_PAUSED("musicPaused", "Paused", StyleKind.CHOICE, choices = listOf("show" to "Show", "dim" to "Dim", "hide" to "Hide")),
    MUSIC_SWAP("musicSwap", "New song", StyleKind.CHOICE, choices = listOf("off" to "Off", "fade" to "Fade", "rise" to "Rise", "slide" to "Slide", "pop" to "Pop")),
    MUSIC_IN("musicIn", "Appear", StyleKind.CHOICE, choices = listOf("off" to "Off", "fade" to "Fade", "rise" to "Rise", "slide" to "Slide", "pop" to "Pop")),
    MUSIC_OUT("musicOut", "Disappear", StyleKind.CHOICE, choices = listOf("off" to "Off", "fade" to "Fade", "slide" to "Slide", "shrink" to "Shrink")),

    /** A circle in the color of the rarity behind the pet. Everything from here on shapes the pet element. */
    PET_DISC("petDisc", "Circle", StyleKind.TOGGLE, requires = "coverPlace", requiresValue = "left|right|top", hideOff = true),
    PET_DISC_COLOR("petDiscColor", "Circle color", StyleKind.COLOR, requires = "petDisc", requiresValue = "true", hideOff = true),
    PET_BADGE("petBadge", "Held item", StyleKind.TOGGLE, requires = "coverPlace", requiresValue = "left|right|top", hideOff = true),
    PET_STAR("petStar", "Skin star", StyleKind.TOGGLE),

    /** Counts levels above the highest one, each as long as the last real level. */
    PET_LEVEL_TEXT("petLevelText", "Text", StyleKind.CHOICE, requires = "musicLine", requiresValue = "true", hideOff = true, choices = listOf(
        "short" to "Lv. 87", "long" to "Level 87", "brackets" to "[Lvl 87]", "number" to "87"
    )),
    PET_LEVEL_PLACE("petLevelPlace", "Place", StyleKind.CHOICE, requires = "musicLine", requiresValue = "true", hideOff = true, choices = listOf(
        "front" to "Before name", "name" to "After name", "right" to "Right"
    )),
    PET_ENDLESS("petEndless", "Extra levels", StyleKind.TOGGLE, requires = "musicLine", requiresValue = "true", hideOff = true),
    PET_PERCENT("petPercent", "Percent", StyleKind.TOGGLE, requires = "musicLine", requiresValue = "true", hideOff = true),
    PET_TOTAL("petTotal", "Total XP", StyleKind.TOGGLE, requires = "musicLine", requiresValue = "true", hideOff = true),
    PET_OVERFLOW("petOverflow", "Overflow XP", StyleKind.TOGGLE, requires = "musicLine", requiresValue = "true", hideOff = true),
    PET_NUMBERS("petNumbers", "Numbers", StyleKind.CHOICE, choices = listOf("auto" to "Auto", "short" to "Short", "full" to "Full")),

    /** Also shows the pets in Exp Share slots that need a perk of the mayor. */
    PET_IDLE("petIdle", "Without perk", StyleKind.TOGGLE, requires = "musicLine", requiresValue = "true", hideOff = true),
    PET_NO_ITEM("petNoItem", "Without item", StyleKind.TOGGLE, requires = "musicLine", requiresValue = "true", hideOff = true),
    PET_GLIDE("petGlide", "Smooth XP", StyleKind.TOGGLE),
    PET_HINT("petHint", "Widget hint", StyleKind.TOGGLE);

    fun css(value: String): String = StyleCss.of(this, value)

    /** The stored number, or null without a usable one. A shared layout can hold any text, so the range of the slider applies here too. */
    internal fun number(values: Map<String, String>?): Int? = values?.get(key)?.toIntOrNull()?.coerceIn(min, max)

    companion object {
        private val colorPattern = Regex("[#~][0-9a-fA-F]{8}")
        private val shortPattern = Regex("#[0-9a-fA-F]{6}")

        fun validColor(value: String) = colorPattern.matches(value)

        /** True when an element has a color that is set to RGB. A host then has to read its colors again with every new [step]. */
        fun moves(style: ElementStyle?) = Rainbow.moves(style)

        /** A number that changes every 50 ms. Compare it with the last one to know when to build RGB colors again. */
        fun step() = Rainbow.step()

        fun css(values: Map<String, String>?): String = StyleCss.of(values)

        /** The stored image name, or null when there is none or when it is not safe to put into CSS. The file may be missing, then nothing draws. */
        fun image(values: Map<String, String>?, prop: StyleProp): String? = values?.get(prop.key)?.takeIf(LibraryFiles::safe)

        fun url(name: String) = "url('" + TextureLibrary.src(name) + "')"

        const val CENTER = 50

        /** The choice of [BORDER_SIDES] with one color per corner. */
        const val CORNERS = "corners"
        const val GLASS = "glass"

        /** The color of a text outline without an own one. */
        const val EDGE_COLOR = "#000000e6"
        const val DEFAULT_SLICE = 4

        fun ring(values: Map<String, String>?) = RING_WIDTH.number(values) ?: 0

        fun color(argb: Int): String = "#%06x%02x".format(argb and 0xFFFFFF, argb ushr 24)

        /** Reads `#rrggbb`, `#rrggbbaa` or `~rrggbbaa` as ARGB, or null when it does not parse. A rainbow gives its color of this moment. */
        fun argb(value: String): Int? {
            val alpha = when {
                colorPattern.matches(value) -> value.substring(7, 9).toInt(16)
                shortPattern.matches(value) -> 255
                else -> return null
            }
            val argb = alpha shl 24 or value.substring(1, 7).toInt(16)
            return if (Rainbow.isRainbow(value)) Rainbow.now(argb) else argb
        }

        fun rgba(value: String): String? {
            val argb = argb(value) ?: return null
            val alpha = ((argb ushr 24) / 255f * 100f).toInt() / 100f
            return "rgba(" + (argb shr 16 and 255) + ", " + (argb shr 8 and 255) + ", " + (argb and 255) + ", " + alpha + ")"
        }
    }
}
