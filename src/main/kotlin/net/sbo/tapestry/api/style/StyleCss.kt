package net.sbo.tapestry.api.style

import net.sbo.tapestry.api.style.StyleProp.*
import net.sbo.tapestry.api.style.StyleProp.Companion.CENTER
import net.sbo.tapestry.api.style.StyleProp.Companion.DEFAULT_SLICE
import net.sbo.tapestry.api.style.StyleProp.Companion.image
import net.sbo.tapestry.api.style.StyleProp.Companion.rgba
import net.sbo.tapestry.api.style.StyleProp.Companion.ring
import net.sbo.tapestry.api.style.StyleProp.Companion.url
import net.sbo.tapestry.library.FontLibrary
import net.sbo.tapestry.library.LibraryFiles

/** Turns stored values into inline CSS for WeaveUI. A value that does not parse is skipped, so a broken save never breaks an element. */
internal object StyleCss {
    private const val RING_RADIUS = 2

    /** The corners of the scoreboard in skyblock.css. */
    private const val LAYER_RADIUS = 5
    private const val SMOOTH_EDGE = 0.08f
    private const val PIXEL_EDGE = 0.125f
    private val EDGES = listOf(-1f to 0f, 1f to 0f, 0f to -1f, 0f to 1f, -0.7f to -0.7f, 0.7f to -0.7f, -0.7f to 0.7f, 0.7f to 0.7f)
    private val SIDES = listOf(BORDER_TOP to "top", BORDER_RIGHT to "right", BORDER_BOTTOM to "bottom", BORDER_LEFT to "left")

    private val byKey = StyleProp.entries.associateBy { it.key }

    /** Empty when the value does not parse or when the element draws the property itself. */
    fun of(prop: StyleProp, value: String): String = when (prop.kind) {
        StyleKind.LENGTH -> {
            val px = value.toIntOrNull()?.coerceIn(prop.min, prop.max)
            if (px == null) "" else when (prop) {
                MIN_WIDTH -> "min-width: ${px}px;"
                MIN_HEIGHT -> "min-height: ${px}px;"
                WIDTH, BOX_WIDTH -> "width: ${px}px;"
                HEIGHT, BOX_HEIGHT -> "height: ${px}px;"
                FRAME_WIDTH -> "width: ${px}px; overflow: hidden;"
                FRAME_HEIGHT -> "height: ${px}px; display: flex; flex-direction: column; justify-content: center; overflow: hidden;"
                PADDING -> "padding: ${px}px;"
                GAP -> "gap: ${px}px;"
                RADIUS -> "border-radius: ${px}px;"
                BORDER_WIDTH -> "border-width: ${px}px; border-style: solid;"
                SIZE -> "font-size: ${px}px;"
                else -> ""
            }
        }
        StyleKind.COLOR -> {
            val color = rgba(value)
            if (color == null) "" else when (prop) {
                BACKGROUND -> "background-color: $color;"
                BORDER_COLOR -> "border-color: $color;"
                COLOR -> "color: $color;"
                else -> ""
            }
        }
        StyleKind.TOGGLE -> when (prop) {
            SMOOTH -> if (value == "true") "image-rendering: smooth;" else ""
            else -> ""
        }
        StyleKind.IMAGE, StyleKind.TEXT -> ""
        StyleKind.CHOICE -> when (prop) {
            FONT -> font(value)
            SHADOW -> textShadow(value, emptyMap())
            ALIGN -> align(value)
            else -> ""
        }
    }

    private fun align(value: String) = when (value) {
        "left" -> "text-align: left; align-items: flex-start;"
        "right" -> "text-align: right; align-items: flex-end;"
        "center" -> "text-align: center; align-items: center;"
        else -> ""
    }

    /** An outline is the text once more in eight directions. Its width follows the font size, for the Minecraft font one of its pixels. */
    private fun textShadow(value: String, values: Map<String, String>) = when (value) {
        "true" -> "text-shadow: 1px 1px 0 rgba(0, 0, 0, 0.75);"
        "outline" -> {
            val color = rgba(values[TEXT_EDGE.key] ?: StyleProp.EDGE_COLOR) ?: "#000000"
            val width = if (values[FONT.key] == "minecraft") PIXEL_EDGE else SMOOTH_EDGE
            EDGES.joinToString(", ", "text-shadow: ", ";") { (x, y) -> "${x * width}em ${y * width}em 0 $color" }
        }
        else -> "text-shadow: none;"
    }

    /** An outline width without a color gets a soft default color. Unknown keys, for example of a newer version, are skipped. */
    fun of(values: Map<String, String>?): String {
        if (values.isNullOrEmpty()) return ""
        val out = StringBuilder()
        for ((key, value) in values) byKey[key]?.let { of(it, value) }?.let { if (it.isNotEmpty()) out.append(it).append(' ') }
        if (BORDER_WIDTH.key in values && BORDER_COLOR.key !in values) out.append("border-color: rgba(255, 255, 255, 0.35);")
        when (values[BORDER_SIDES.key]) {
            "true" -> sideBorders(values, out)
            StyleProp.CORNERS -> out.append("border-color: transparent; ")
        }
        if (values[SHADOW.key] == "outline") out.append(textShadow("outline", values)).append(' ')
        shadows(values, out)
        if (!faded(values)) background(values, out)
        return out.toString()
    }

    private fun sideBorders(values: Map<String, String>, out: StringBuilder) {
        for ((prop, side) in SIDES) values[prop.key]?.let(::rgba)?.let { out.append("border-$side-color: $it; ") }
    }

    /** True when the image needs a layer of its own, because CSS has no opacity for a background. */
    private fun faded(values: Map<String, String>) = IMAGE_ALPHA.number(values)?.let { it < IMAGE_ALPHA.max } == true

    fun layerRadius(values: Map<String, String>) = ((RADIUS.number(values) ?: LAYER_RADIUS) - (BORDER_WIDTH.number(values) ?: 0)).coerceAtLeast(0)

    /** The look of the layer with a see through image, or null when the image is part of the frame. It lies inside of the outline. */
    fun imageLayer(values: Map<String, String>?): String? {
        val percent = IMAGE_ALPHA.number(values) ?: return null
        if (values == null || !faded(values) || image(values, IMAGE) == null) return null
        val out = StringBuilder("opacity: ${percent / 100f}; ")
        out.append("border-radius: ").append(layerRadius(values)).append("px; ")
        if (values[SMOOTH.key] == "true") out.append("image-rendering: smooth; ")
        background(values, out)
        return out.toString()
    }

    /** A missing file gives its family too. Until the file is there the text shows in Inter. */
    private fun font(value: String) = when {
        value == "inter" || value == "minecraft" -> "font-family: $value;"
        LibraryFiles.safe(value) && FontLibrary.supported(value) -> "font-family: " + FontLibrary.family(value) + ";"
        else -> ""
    }

    /**
     * The frame image. Stretch is the WeaveUI default for a layer without size, so it fills the box with its corners.
     * A 9-slice is a `border-image` with an own width, so it takes no layout space and the border stays as it is.
     */
    private fun background(values: Map<String, String>, out: StringBuilder) {
        val name = image(values, IMAGE) ?: return
        val url = url(name)
        val mode = values[IMAGE_MODE.key] ?: "stretch"
        if (mode == "slice") {
            val slice = SLICE.number(values) ?: DEFAULT_SLICE
            val edge = EDGE.number(values) ?: slice
            val fill = if (values[SLICE_FILL.key] == "false") "" else " fill"
            out.append("border-image: $url $slice$fill / ${edge}px stretch;")
            return
        }
        out.append("background-image: $url;")
        val size = when (mode) {
            "fit" -> " background-size: contain;"
            "fill" -> " background-size: cover;"
            "center", "tile" -> ""
            else -> return
        }
        val repeat = if (mode == "tile") "repeat" else "no-repeat"
        out.append("$size background-position: ${IMAGE_X.number(values) ?: CENTER}% ${IMAGE_Y.number(values) ?: CENTER}%; background-repeat: $repeat;")
    }

    /** The ring is a border around the content. The shadow then follows the whole box including the ring. */
    private fun shadows(values: Map<String, String>, out: StringBuilder) {
        val soft = FRAME_SHADOW.number(values) ?: 0
        if (soft > 0) {
            val color = values[FRAME_SHADOW_COLOR.key]?.let(::rgba) ?: "rgba(0, 0, 0, 0.6)"
            out.append("box-shadow: 0 ").append((soft + 2) / 4).append("px ").append(soft).append("px ").append(color).append("; ")
        }
        val ring = ring(values)
        val drop = DROP.number(values) ?: 0
        if (ring > 0) {
            val color = values[RING_COLOR.key]?.let(::rgba) ?: "rgba(255, 255, 255, 0.35)"
            val radius = (RADIUS.number(values) ?: RING_RADIUS) + ring
            out.append("box-sizing: content-box; border: ").append(ring).append("px solid ").append(color)
                .append("; background-color: ").append(color).append("; margin: -").append(ring).append("px; border-radius: ")
                .append(radius).append("px;")
        }
        if (drop == 0) return
        out.append("box-shadow: ").append(drop).append("px ").append(drop).append("px 0 ")
        out.append(values[DROP_COLOR.key]?.let(::rgba) ?: "rgba(0, 0, 0, 0.6)").append(';')
    }
}
