package net.sbo.tapestry.style

import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp

/**
 * The stored style of one element with cached inline CSS per part. Drawing cached content never needs the strings, so only [advance] runs
 * per frame.
 */
internal class ElementLook(private val parts: List<StylePart> = emptyList()) {
    var source: ElementStyle = emptyMap()
        private set

    var revision = 0
        private set
    private val cache = HashMap<String, String>()

    /** The colors of the corners do not count, [net.sbo.tapestry.element.effect.FrameEffects] draws them without the document. */
    var moving = false
        private set

    private var step = 0L
    var track = Looks.TRACK_WIDTH

    /** Moves rainbow colors on. True when a color moved and the element has to rebuild. */
    fun advance(): Boolean {
        if (!moving) return false
        val now = Rainbow.step()
        if (now == step) return false
        step = now
        cache.clear()
        return true
    }

    /** Takes over the stored style. The map is kept and must not change later. True when the element has to rebuild. */
    fun update(next: ElementStyle): Boolean {
        if (next === source) return false
        val changed = next != source
        source = next
        if (changed) {
            cache.clear()
            moving = next.values.any { part -> part.any { (key, value) -> key !in cornerKeys && Rainbow.isRainbow(value) && StyleProp.validColor(value) } }
            revision++
        }
        return changed
    }

    fun css(part: String): String = cache.getOrPut(part) { StyleProp.css(offered(part)) }

    /**
     * Stored values of properties the part no longer offers are skipped. An older save keeps them on disk.
     * They would show without a control to change them. Parts outside [parts] keep all values.
     */
    private fun offered(part: String): Map<String, String>? {
        val values = source[part] ?: return null
        val known = parts.firstOrNull { it.key == part } ?: return values
        return values.filterKeys { key -> known.props.any { it.key == key } }
    }

    /** Comes after the CSS of the frame. A fixed size leaves room, so the content sits in its middle. */
    fun centered(direction: String): String {
        val fixed = value(Looks.FRAME, StyleProp.FRAME_WIDTH) != null || value(Looks.FRAME, StyleProp.FRAME_HEIGHT) != null
        return if (fixed) "flex-direction: $direction; align-items: center; justify-content: center;" else ""
    }

    fun color(part: String, prop: StyleProp): String? = source[part]?.get(prop.key)?.takeIf { StyleProp.validColor(it) }

    fun value(part: String, prop: StyleProp): String? = source[part]?.get(prop.key)

    /** The stored value or the default. Null when the part does not offer [prop]. */
    fun shown(part: String, prop: StyleProp): String? {
        val known = parts.firstOrNull { it.key == part } ?: return value(part, prop)
        return if (prop in known.props) value(part, prop) ?: known.defaults[prop] else null
    }

    fun length(part: String, prop: StyleProp): Int? = prop.number(source[part])

    companion object {
        val corners = listOf(StyleProp.BORDER_TOP_LEFT, StyleProp.BORDER_BOTTOM_LEFT, StyleProp.BORDER_BOTTOM_RIGHT, StyleProp.BORDER_TOP_RIGHT)
        private val cornerKeys = corners.mapTo(HashSet()) { it.key }
    }
}
