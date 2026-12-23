package net.sbo.tapestry.api

import net.sbo.tapestry.textures.FontLibrary
import net.sbo.tapestry.textures.TextureLibrary

/** Part key to property key to value. Stored per element in [EditorSettings.styles]. */
typealias ElementStyle = Map<String, Map<String, String>>

enum class StyleKind { LENGTH, COLOR, TOGGLE, CHOICE, IMAGE, TEXT }

/**
 * Every property the Customize view can change. Values are stored as text.
 * Lengths are whole GUI pixels. Colors are `#rrggbbaa`. Toggles are `true` or `false`. A choice is one key of [choices].
 * [FRAME_HEIGHT] is the fixed height of a whole element with its content centered. Content taller than that is cut.
 * [RING_WIDTH] draws an outline outside the box, so the content keeps its size. It is a border in the outline color with the
 * same background behind the content. The box switches to `content-box` and a negative margin, so size and place stay the same.
 * A ring as `box-shadow` left a see through line at a scaled HUD: the ring edge and the content edge both blend on the same pixel.
 * [DROP] adds a hard shadow below and right as `box-shadow`.
 * [SHADOW] also gives an icon a hard shadow filter. [ICON_OUTLINE] switches the icon to a variant with a dark outline in the SVG.
 * [TEXT_ALIGN] places the text beside an icon at the top, middle or bottom of the icon.
 * An image value is a file name in the texture folder (see [TextureLibrary]). [IMAGE] is the background of a frame.
 * [IMAGE_MODE] places it: stretched, fitted, filling, centered, tiled or as a 9-slice frame. A 9-slice cuts [SLICE] image px
 * from every side and draws them [EDGE] GUI px wide (the slice width while unset). [SLICE_FILL] also draws the middle.
 * [FILL_IMAGE] and [TRACK_IMAGE] lie over the fill and the empty part of a bar. They span the whole bar, so the fill reveals them.
 * [IMAGE_X] and [IMAGE_Y] move a fitted, filling, centered or tiled image inside the frame, in percent like `background-position`.
 * 0 is the left or top edge, 100 the right or bottom edge, 50 the middle.
 * [SMOOTH] samples every image of the part linearly. Off keeps pixel art sharp. It is usable once any image of the part is set.
 * Rows of image options with [hideOff] are left out while their condition is unmet, so a part without an image stays short.
 * [SHAPE] up to [CROSS_IMAGE] style the custom crosshair. They emit no CSS, the crosshair builds its own pieces.
 * Each shape shows only the rows it uses, so the Image shape only offers the file and [SMOOTH].
 * [SLOT_SIZE] [SELECTED] [DIRECTION] and [OFFHAND] style the custom hotbar and emit no CSS either.
 * [HEART_STYLE] up to [FLASH] style Health shown as hearts. [BOX_WIDTH] and [BOX_HEIGHT] size a free frame up to a screen.
 * [TAB_ROWS] up to [SELF_TOP] arrange and color the custom tab list, which draws them itself.
 * [SERVER_ICONS] chooses between own icons and those of the Hypixel resource pack. Auto takes the ones that fit the font.
 * [CHAT_BOX] up to [CHAT_RIGHT_CLICK] shape the custom chat, its input and its extras.
 * Only these properties emit CSS. A value that does not parse is skipped. Colors are written as `rgba()`.
 * [requires] names another property of the same part. Without [requiresValue] it has to be a length above zero or a set image.
 * With [requiresValue] it has to equal that value or one of several values split by `|`. Until then the row is shown disabled.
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
    FRAME_HEIGHT("frameHeight", "Height", StyleKind.LENGTH, 8, 160),
    PADDING("padding", "Padding", StyleKind.LENGTH, 0, 16),
    GAP("gap", "Spacing", StyleKind.LENGTH, 0, 16),
    RADIUS("radius", "Corners", StyleKind.LENGTH, 0, 16),
    BACKGROUND("background", "Background", StyleKind.COLOR),
    BORDER_WIDTH("borderWidth", "Outline", StyleKind.LENGTH, 0, 4),
    BORDER_COLOR("borderColor", "Outline color", StyleKind.COLOR, requires = "borderWidth"),
    BORDER_SIDES("borderSides", "Side colors", StyleKind.TOGGLE, requires = "borderWidth", hideOff = true),
    BORDER_TOP("borderTop", "Top color", StyleKind.COLOR, requires = "borderSides", requiresValue = "true", hideOff = true),
    BORDER_RIGHT("borderRight", "Right color", StyleKind.COLOR, requires = "borderSides", requiresValue = "true", hideOff = true),
    BORDER_BOTTOM("borderBottom", "Bottom color", StyleKind.COLOR, requires = "borderSides", requiresValue = "true", hideOff = true),
    BORDER_LEFT("borderLeft", "Left color", StyleKind.COLOR, requires = "borderSides", requiresValue = "true", hideOff = true),
    RING_WIDTH("ringWidth", "Outline", StyleKind.LENGTH, 0, 3),
    RING_COLOR("ringColor", "Outline color", StyleKind.COLOR, requires = "ringWidth"),
    DROP("drop", "Shadow", StyleKind.LENGTH, 0, 4),
    DROP_COLOR("dropColor", "Shadow color", StyleKind.COLOR, requires = "drop"),
    COLOR("color", "Text color", StyleKind.COLOR),
    VALUE_COLOR("valueColor", "Values", StyleKind.COLOR),
    DETAIL_COLOR("detailColor", "Details", StyleKind.COLOR),
    FILL_MODE("fillMode", "Fill", StyleKind.CHOICE, choices = listOf("solid" to "Solid", "gradient" to "Gradient")),
    FILL("fill", "Color", StyleKind.COLOR),
    FILL_END("fillEnd", "Color to", StyleKind.COLOR, requires = "fillMode", requiresValue = "gradient"),
    OVERFLOW_FILL("overflowFill", "Overflow", StyleKind.COLOR),
    ABSORB_FILL("absorbFill", "Absorption", StyleKind.COLOR),
    SIZE("size", "Text size", StyleKind.LENGTH, 5, 16),
    ICON_SIZE("iconSize", "Icon size", StyleKind.LENGTH, 6, 24),
    TEXT_ALIGN("textAlign", "Text align", StyleKind.CHOICE, choices = listOf("top" to "Top", "center" to "Center", "bottom" to "Bottom")),
    SHADOW("shadow", "Shadow", StyleKind.TOGGLE),
    ICON_OUTLINE("iconOutline", "Icon outline", StyleKind.TOGGLE),
    FONT("font", "Font", StyleKind.CHOICE, choices = listOf("inter" to "Inter", "minecraft" to "Minecraft")),
    ALIGN("align", "Align", StyleKind.CHOICE, choices = listOf("left" to "Left", "center" to "Center", "right" to "Right")),
    LABEL("label", "Show as", StyleKind.CHOICE, choices = listOf("text" to "Text", "icon" to "Icon", "both" to "Both")),
    XP_LABEL("xpLabel", "Show", StyleKind.CHOICE, choices = listOf("off" to "Off", "icon" to "Icon", "percent" to "Percent", "both" to "Both")),
    SHOW_ICON("showIcon", "Show icon", StyleKind.TOGGLE),
    IMAGE("image", "Image", StyleKind.IMAGE),
    IMAGE_MODE("imageMode", "Image fit", StyleKind.CHOICE, requires = "image", hideOff = true, choices = listOf(
        "stretch" to "Stretch", "fit" to "Fit", "fill" to "Fill", "center" to "Center", "tile" to "Tile", "slice" to "9-slice"
    )),
    IMAGE_X("imageX", "Position X", StyleKind.LENGTH, 0, 100, requires = "imageMode", requiresValue = "fit|fill|center|tile", hideOff = true),
    IMAGE_Y("imageY", "Position Y", StyleKind.LENGTH, 0, 100, requires = "imageMode", requiresValue = "fit|fill|center|tile", hideOff = true),
    SLICE("slice", "Slice", StyleKind.LENGTH, 1, 64, requires = "imageMode", requiresValue = "slice", hideOff = true),
    EDGE("edge", "Edge", StyleKind.LENGTH, 1, 32, requires = "imageMode", requiresValue = "slice", hideOff = true),
    SLICE_FILL("sliceFill", "Fill middle", StyleKind.TOGGLE, requires = "imageMode", requiresValue = "slice", hideOff = true),
    FILL_IMAGE("fillImage", "Fill image", StyleKind.IMAGE),
    TRACK_IMAGE("trackImage", "Empty image", StyleKind.IMAGE),
    SMOOTH("smooth", "Smooth", StyleKind.TOGGLE, hideOff = true),
    SHAPE("shape", "Shape", StyleKind.CHOICE, choices = listOf(
        "cross" to "Cross", "t" to "T", "circle" to "Circle", "dot" to "Dot", "image" to "Image"
    )),
    CROSS_COLOR("crossColor", "Color", StyleKind.COLOR, requires = "shape", requiresValue = "cross|t|circle|dot", hideOff = true),
    ARM("arm", "Length", StyleKind.LENGTH, 1, 24, requires = "shape", requiresValue = "cross|t|circle", hideOff = true),
    THICKNESS("thickness", "Thickness", StyleKind.LENGTH, 1, 6, requires = "shape", requiresValue = "cross|t|circle|dot", hideOff = true),
    CROSS_GAP("crossGap", "Gap", StyleKind.LENGTH, 0, 12, requires = "shape", requiresValue = "cross|t", hideOff = true),
    DOT("dot", "Center dot", StyleKind.TOGGLE, requires = "shape", requiresValue = "cross|t|circle", hideOff = true),
    CROSS_OUTLINE("crossOutline", "Outline", StyleKind.LENGTH, 0, 3, requires = "shape", requiresValue = "cross|t|circle|dot", hideOff = true),
    CROSS_OUTLINE_COLOR("crossOutlineColor", "Outline color", StyleKind.COLOR, requires = "crossOutline", hideOff = true),
    CROSS_IMAGE("crossImage", "Image", StyleKind.IMAGE, requires = "shape", requiresValue = "image", hideOff = true),
    SLOT_SIZE("slotSize", "Slot size", StyleKind.LENGTH, 16, 32),
    SELECTED("selected", "Selected", StyleKind.COLOR),
    DIRECTION("direction", "Direction", StyleKind.CHOICE, choices = listOf("horizontal" to "Row", "vertical" to "Column")),
    OFFHAND("offhand", "Offhand", StyleKind.TOGGLE),
    HEART_STYLE("heartStyle", "Style", StyleKind.CHOICE, choices = listOf("vector" to "Vector", "pixel" to "Pixel")),
    HEART_COUNT("heartCount", "Hearts", StyleKind.LENGTH, 1, 40),
    HEART_ROW("heartRow", "Per row", StyleKind.LENGTH, 1, 20),
    HEART_SIZE("heartSize", "Size", StyleKind.LENGTH, 6, 18),
    HEART_GAP("heartGap", "Spacing", StyleKind.LENGTH, 0, 4),
    GOLDEN("golden", "Golden above max", StyleKind.TOGGLE),
    PULSE("pulse", "Low health pulse", StyleKind.TOGGLE),
    FLASH("flash", "Damage flash", StyleKind.TOGGLE),
    PREFIX("prefix", "Label", StyleKind.TEXT),
    COLORED_MONTH("coloredMonth", "Season color", StyleKind.TOGGLE),
    HIDE_DUNGEON("hideDungeon", "Hide in runs", StyleKind.TOGGLE),
    HIDE_OUTSIDE_SLAYER("hideOutsideSlayer", "Only in slayer areas", StyleKind.TOGGLE),
    SORT_EVENTS("sortEvents", "Priority order", StyleKind.TOGGLE),
    MARK_UNKNOWN("markUnknown", "Mark unknown", StyleKind.TOGGLE),
    OUTSIDE_SKYBLOCK("outsideSkyblock", "Outside SkyBlock", StyleKind.TOGGLE),
    EVERY_TICK("everyTick", "Update every tick", StyleKind.TOGGLE),
    CLICK_ACTIONS("clickActions", "Click actions in chat", StyleKind.TOGGLE),
    PIGGY_LABEL("piggyLabel", "Piggy", StyleKind.CHOICE, choices = listOf("server" to "Auto", "purse" to "Purse")),
    TAB_BALANCE("tabBalance", "From Tab", StyleKind.TOGGLE),
    PERKS("perks", "Perks", StyleKind.TOGGLE),
    SHOW_LEVEL("showLevel", "Level", StyleKind.TOGGLE),
    SHOW_LEADER("showLeader", "Leader", StyleKind.TOGGLE),
    HIDE_TAB("hideTab", "Hide on Tab", StyleKind.TOGGLE),
    HIDE_CHAT("hideChat", "Hide in chat", StyleKind.TOGGLE),
    HIDE_DEBUG("hideDebug", "Hide on F3", StyleKind.TOGGLE),
    SEPARATORS("separators", "Blank lines", StyleKind.CHOICE, choices = listOf("off" to "Off", "one" to "One", "all" to "All")),
    TRIM_EDGES("trimEdges", "Trim edges", StyleKind.TOGGLE, requires = "separators", requiresValue = "one|all", hideOff = true),
    MIN_WIDTH("minWidth", "Min width", StyleKind.LENGTH, 0, 240),
    MIN_HEIGHT("minHeight", "Min height", StyleKind.LENGTH, 0, 240),
    CUSTOM_TEXT("customText", "Text", StyleKind.TEXT),
    COMPACT("compact", "Compact", StyleKind.TOGGLE),
    CLOCK_24("clock24", "24-hour clock", StyleKind.TOGGLE),
    DATE_ORDER("dateOrder", "Date", StyleKind.CHOICE, choices = listOf("server" to "Auto", "day" to "DMY", "year" to "YMD")),
    BOX_WIDTH("boxWidth", "Width", StyleKind.LENGTH, 1, 1000),
    BOX_HEIGHT("boxHeight", "Height", StyleKind.LENGTH, 1, 600),
    TAB_ROWS("tabRows", "Max rows", StyleKind.LENGTH, 8, 60),
    TAB_HEADS("tabHeads", "Heads", StyleKind.TOGGLE),
    TAB_LEVEL("tabLevel", "Levels", StyleKind.TOGGLE),
    TAB_SORT("tabSort", "Sort by", StyleKind.CHOICE, choices = listOf("server" to "Server", "level" to "Level", "name" to "Name")),
    SELF_COLOR("selfColor", "Your row", StyleKind.COLOR),
    TITLE_COLOR("titleColor", "Title", StyleKind.COLOR),
    SPLIT_VALUES("splitValues", "Values right", StyleKind.TOGGLE),
    TAB_HEADER("tabHeader", "Header", StyleKind.TOGGLE),
    TAB_FOOTER("tabFooter", "Footer", StyleKind.TOGGLE),
    TAB_KEEP("tabKeep", "Stay open", StyleKind.TOGGLE),
    TAB_PER_ROW("tabPerRow", "Per row", StyleKind.LENGTH, 1, 12, requires = "direction", requiresValue = "horizontal", hideOff = true),
    TAB_LIMIT("tabLimit", "Max players", StyleKind.LENGTH, 1, 80),
    SELF_TOP("selfTop", "You on top", StyleKind.TOGGLE),
    SERVER_ICONS("serverIcons", "Icons", StyleKind.CHOICE, choices = listOf("auto" to "Auto", "vector" to "Vector", "pixel" to "Pixel")),
    CHAT_BOX("chatBox", "Box", StyleKind.CHOICE, choices = listOf("panel" to "One panel", "lines" to "Per line")),
    CHAT_FIT("chatFit", "Fit to text", StyleKind.TOGGLE),
    CHAT_INPUT("chatInput", "Own look", StyleKind.TOGGLE),
    CHAT_INPUT_WIDTH("chatInputWidth", "Width", StyleKind.CHOICE, choices = listOf("chat" to "Like chat", "full" to "Full screen")),
    CHAT_REPEATS("chatStack", "Repeats", StyleKind.CHOICE, choices = listOf("off" to "Show all", "stack" to "Stack (2x)")),
    CHAT_HISTORY("chatHistory", "Max lines", StyleKind.LENGTH, 100, 5000),
    CHAT_ANIMATION("chatAnimation", "Animation", StyleKind.CHOICE, choices = listOf("off" to "Off", "fade" to "Fade", "slide" to "Slide")),
    CHAT_SEARCH("chatSearch", "Search", StyleKind.TOGGLE),
    CHAT_RIGHT_CLICK("chatRightClick", "Right click", StyleKind.CHOICE, choices = listOf("off" to "Nothing", "copy" to "Copies"));

    /** The CSS for one value, or an empty string when the value does not parse. Fill colors and choices besides [ALIGN] are drawn by the source. */
    fun css(value: String): String = when (kind) {
        StyleKind.LENGTH -> {
            val px = value.toIntOrNull()?.coerceIn(min, max)
            if (px == null) "" else when (this) {
                MIN_WIDTH -> "min-width: ${px}px;"
                MIN_HEIGHT -> "min-height: ${px}px;"
                WIDTH -> "width: ${px}px;"
                BOX_WIDTH -> "width: ${px}px;"
                BOX_HEIGHT -> "height: ${px}px;"
                HEIGHT -> "height: ${px}px;"
                FRAME_HEIGHT -> "height: ${px}px; display: flex; flex-direction: column; justify-content: center; overflow: hidden;"
                PADDING -> "padding: ${px}px;"
                GAP -> "gap: ${px}px;"
                RADIUS -> "border-radius: ${px}px;"
                BORDER_WIDTH -> "border-width: ${px}px; border-style: solid;"
                RING_WIDTH, DROP, ICON_SIZE, SLICE, EDGE, IMAGE_X, IMAGE_Y, ARM, THICKNESS, CROSS_GAP, CROSS_OUTLINE, SLOT_SIZE, HEART_COUNT, HEART_ROW, HEART_SIZE, HEART_GAP, TAB_ROWS, TAB_PER_ROW, TAB_LIMIT, CHAT_HISTORY -> ""
                else -> "font-size: ${px}px;"
            }
        }
        StyleKind.COLOR -> {
            val color = rgba(value)
            if (color == null) "" else when (this) {
                BACKGROUND -> "background-color: $color;"
                BORDER_COLOR -> "border-color: $color;"
                COLOR -> "color: $color;"
                else -> ""
            }
        }
        StyleKind.TOGGLE -> when (this) {
            SHADOW -> if (value == "true") "text-shadow: 1px 1px 0 rgba(0, 0, 0, 0.75);" else "text-shadow: none;"
            SMOOTH -> if (value == "true") "image-rendering: smooth;" else ""
            else -> ""
        }
        StyleKind.IMAGE, StyleKind.TEXT -> ""
        StyleKind.CHOICE -> if (this == FONT) font(value) else if (this != ALIGN) "" else when (value) {
            "left" -> "text-align: left; align-items: flex-start;"
            "right" -> "text-align: right; align-items: flex-end;"
            "center" -> "text-align: center; align-items: center;"
            else -> ""
        }
    }

    companion object {
        /** Inter and Minecraft come with WeaveUI. A file name from the font folder uses that font. Another value draws nothing new. */
        private fun font(value: String) = when {
            value == "inter" || value == "minecraft" -> "font-family: $value;"
            FontLibrary.exists(value) -> "font-family: " + FontLibrary.family(value) + ";"
            else -> ""
        }

        private val colorPattern = Regex("#[0-9a-fA-F]{8}")
        private val shortPattern = Regex("#[0-9a-fA-F]{6}")
        private val byKey = entries.associateBy { it.key }

        fun validColor(value: String) = colorPattern.matches(value)

        /** Inline CSS for one part. An outline width without a color gets a soft default color. */
        fun css(values: Map<String, String>?): String {
            if (values.isNullOrEmpty()) return ""
            val out = StringBuilder()
            for ((key, value) in values) byKey[key]?.css(value)?.let { if (it.isNotEmpty()) out.append(it).append(' ') }
            if (BORDER_WIDTH.key in values && BORDER_COLOR.key !in values) out.append("border-color: rgba(255, 255, 255, 0.35);")
            if (values[BORDER_SIDES.key] == "true") sideBorders(values, out)
            shadows(values, out)
            background(values, out)
            return out.toString()
        }

        private fun sideBorders(values: Map<String, String>, out: StringBuilder) {
            values[BORDER_TOP.key]?.let(::rgba)?.let { out.append("border-top-color: ").append(it).append("; ") }
            values[BORDER_RIGHT.key]?.let(::rgba)?.let { out.append("border-right-color: ").append(it).append("; ") }
            values[BORDER_BOTTOM.key]?.let(::rgba)?.let { out.append("border-bottom-color: ").append(it).append("; ") }
            values[BORDER_LEFT.key]?.let(::rgba)?.let { out.append("border-left-color: ").append(it).append("; ") }
        }

        /** The stored image name when it is safe to put into CSS. The file may still be missing, then nothing draws. */
        fun image(values: Map<String, String>?, prop: StyleProp): String? = values?.get(prop.key)?.takeIf { TextureLibrary.safe(it) }

        /** `url('...')` of a texture file name. */
        fun url(name: String) = "url('" + TextureLibrary.src(name) + "')"

        /**
         * The frame image. Stretch is the WeaveUI default for a layer without size, so it fills the box with its corners.
         * A 9-slice is a `border-image` with an own width, so it takes no layout space and the border stays as it is.
         */
        private fun background(values: Map<String, String>, out: StringBuilder) {
            val name = image(values, IMAGE) ?: return
            val url = url(name)
            val x = values[IMAGE_X.key]?.toIntOrNull()?.coerceIn(0, 100) ?: CENTER
            val y = values[IMAGE_Y.key]?.toIntOrNull()?.coerceIn(0, 100) ?: CENTER
            val position = "; background-position: $x% $y%"
            when (values[IMAGE_MODE.key] ?: "stretch") {
                "fit" -> out.append("background-image: ").append(url).append("; background-size: contain").append(position).append("; background-repeat: no-repeat;")
                "fill" -> out.append("background-image: ").append(url).append("; background-size: cover").append(position).append("; background-repeat: no-repeat;")
                "center" -> out.append("background-image: ").append(url).append(position).append("; background-repeat: no-repeat;")
                "tile" -> out.append("background-image: ").append(url).append(position).append("; background-repeat: repeat;")
                "slice" -> {
                    val slice = values[SLICE.key]?.toIntOrNull()?.coerceIn(SLICE.min, SLICE.max) ?: DEFAULT_SLICE
                    val edge = values[EDGE.key]?.toIntOrNull()?.coerceIn(EDGE.min, EDGE.max) ?: slice
                    val fill = if (values[SLICE_FILL.key] == "false") "" else " fill"
                    out.append("border-image: ").append(url).append(' ').append(slice).append(fill).append(" / ").append(edge).append("px stretch;")
                }
                else -> out.append("background-image: ").append(url).append(';')
            }
        }

        /** Default image position in percent: the middle. */
        const val CENTER = 50

        /** Slice of a 9-slice frame while none is stored, in image px. */
        const val DEFAULT_SLICE = 4

        /** Width of the outline ring of [values] in GUI px. */
        fun ring(values: Map<String, String>?) = values?.get(RING_WIDTH.key)?.toIntOrNull()?.coerceIn(0, RING_WIDTH.max) ?: 0

        /** The ring is a border around the content. The shadow then follows the whole box including the ring. */
        private fun shadows(values: Map<String, String>, out: StringBuilder) {
            val ring = ring(values)
            val drop = values[DROP.key]?.toIntOrNull()?.coerceIn(0, DROP.max) ?: 0
            if (ring > 0) {
                val color = values[RING_COLOR.key]?.let(::rgba) ?: "rgba(255, 255, 255, 0.35)"
                val radius = (values[RADIUS.key]?.toIntOrNull()?.coerceIn(RADIUS.min, RADIUS.max) ?: RING_RADIUS) + ring
                out.append("box-sizing: content-box; border: ").append(ring).append("px solid ").append(color)
                    .append("; background-color: ").append(color).append("; margin: -").append(ring).append("px; border-radius: ")
                    .append(radius).append("px;")
            }
            if (drop == 0) return
            out.append("box-shadow: ").append(drop).append("px ").append(drop).append("px 0 ")
            out.append(values[DROP_COLOR.key]?.let(::rgba) ?: "rgba(0, 0, 0, 0.6)").append(';')
        }

        /** Corner radius of the only part with a ring, the bar, while none is stored. skyblock.css sets the same. */
        private const val RING_RADIUS = 2

        fun color(argb: Int): String = "#%06x%02x".format(argb and 0xFFFFFF, argb ushr 24)

        fun argb(value: String): Int? {
            val alpha = when {
                colorPattern.matches(value) -> value.substring(7, 9).toInt(16)
                shortPattern.matches(value) -> 255
                else -> return null
            }
            return alpha shl 24 or value.substring(1, 7).toInt(16)
        }

        /** `#rrggbb` or `#rrggbbaa` as `rgba()`. Null when the value does not parse. */
        fun rgba(value: String): String? {
            val argb = argb(value) ?: return null
            val alpha = ((argb ushr 24) / 255f * 100f).toInt() / 100f
            return "rgba(" + (argb shr 16 and 255) + ", " + (argb shr 8 and 255) + ", " + (argb and 255) + ", " + alpha + ")"
        }
    }
}

/**
 * One stylable part of an element. [defaults] holds the value shown while a property is unset.
 * [titles] renames a property for this part, like Background as Track on a bar.
 */
class StylePart(
    val key: String,
    val title: String,
    val defaults: Map<StyleProp, String>,
    private val titles: Map<StyleProp, String> = emptyMap()
) {
    val props get() = defaults.keys

    fun title(prop: StyleProp) = titles[prop] ?: prop.title
}
