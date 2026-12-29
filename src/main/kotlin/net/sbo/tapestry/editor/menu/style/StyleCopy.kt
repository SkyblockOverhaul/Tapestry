package net.sbo.tapestry.editor.menu.style

import java.util.EnumSet
import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.api.style.StyleKind
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.style.Looks

/**
 * Copies the look of one element onto another. Parts match by key, and a Value part also matches a Text part.
 * Only properties both parts offer are written, everything else on the target stays as it is.
 * Texts like labels are never copied. The anchor belongs to the place and is not copied either. Sizes and the direction only copy between elements that start out the same.
 */
internal object StyleCopy {
    /** Copied only when both elements start with the same value, else a bar would get the size of a scoreboard. */
    private val sizes = EnumSet.of(
        StyleProp.WIDTH, StyleProp.FRAME_WIDTH, StyleProp.FRAME_HEIGHT, StyleProp.MIN_WIDTH, StyleProp.MIN_HEIGHT, StyleProp.BOX_WIDTH, StyleProp.BOX_HEIGHT,
        StyleProp.SLOT_SIZE, StyleProp.DIRECTION
    )

    private val accents = EnumSet.of(
        StyleProp.COLOR, StyleProp.FILL, StyleProp.FILL_END, StyleProp.OVERFLOW_FILL, StyleProp.ABSORB_FILL, StyleProp.CROSS_COLOR
    )

    private fun source(part: StylePart, from: List<StylePart>): StylePart? = from.firstOrNull { it.key == part.key } ?: when (part.key) {
        Looks.VALUE -> from.firstOrNull { it.key == Looks.TEXT }
        Looks.TEXT -> from.firstOrNull { it.key == Looks.VALUE }
        else -> null
    }

    /** True when [prop] is copied between two parts with these defaults. An empty default means the element picks the value itself. */
    private fun copies(prop: StyleProp, from: String, to: String, colors: Boolean) = when (prop) {
        in sizes -> from == to
        StyleProp.GROW_X, StyleProp.GROW_Y -> false
        in accents -> colors || from == to && from.isNotEmpty()
        else -> prop.kind != StyleKind.TEXT
    }

    fun possible(from: List<StylePart>, to: List<StylePart>) = to.any { part ->
        val match = source(part, from)
        match != null && part.props.any { it in match.props && it.kind != StyleKind.TEXT }
    }

    /**
     * The style of the target with the values of the source. A property the source never changed takes its default, unless both share it.
     * Without [colors] the target keeps the text and bar colors that make it recognizable, like red Health and blue Mana.
     */
    fun merge(from: List<StylePart>, fromStyle: ElementStyle, to: List<StylePart>, toStyle: ElementStyle, colors: Boolean): ElementStyle {
        val result = LinkedHashMap(toStyle)
        for (part in to) {
            val match = source(part, from) ?: continue
            val stored = fromStyle[match.key].orEmpty()
            val values = LinkedHashMap(toStyle[part.key].orEmpty())
            for ((prop, own) in part.defaults) {
                val default = match.defaults[prop] ?: continue
                if (!copies(prop, default, own, colors)) continue
                val value = stored[prop.key] ?: default.takeIf { it != own && it.isNotEmpty() }
                if (value == null) values.remove(prop.key) else values[prop.key] = value
            }
            if (values.isEmpty()) result.remove(part.key) else result[part.key] = values
        }
        return result
    }
}
