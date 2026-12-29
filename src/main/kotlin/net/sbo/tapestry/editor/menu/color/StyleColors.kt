package net.sbo.tapestry.editor.menu.color

import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.api.style.StyleKind
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.style.HiddenColors
import net.sbo.tapestry.style.Looks

/**
 * Finds and changes one color in the styles of all elements. Two colors are the same when their tone is, so the opacity does not count and every place
 * keeps its own. Only stored colors count, not the defaults.
 */
internal object StyleColors {
    private const val TONE = 7
    private const val CLEAR = "00"
    private val props = StyleProp.entries.filter { it.kind == StyleKind.COLOR }.associateBy { it.key }
    private val keys = props.keys

    /** Rows of these parts pass their colors on to the other rows of the element. */
    private val shared = listOf(Looks.ROWS, TabList.WIDGETS)

    /** One color of one element. */
    class Place(val element: String, val part: String, val prop: StyleProp) {
        /** Stored in the layout for a hidden place. */
        val id get() = HiddenColors.id(element, part, prop.key)
    }

    /** The color without its opacity, or null when it does not parse. RGB is a tone of its own. */
    fun tone(color: String?) = color?.takeIf(StyleProp::validColor)?.take(TONE)?.lowercase()

    /** How many visible places have the tone of [color], together with [place]. Those in [hidden] do not count, besides [place] itself. */
    fun uses(styles: Map<String, ElementStyle>, color: String, place: Place?, hidden: Set<String> = emptySet()): Int {
        val tone = tone(color) ?: return 0
        val others = if (place == null) hidden else hidden - place.id
        return (all(styles, others).firstOrNull { it.first == tone }?.second ?: 0) + if (place != null && stands(styles, place, tone)) 1 else 0
    }

    /** True when [place] shows the color without storing it or taking it from another place that does. */
    private fun stands(styles: Map<String, ElementStyle>, place: Place, tone: String): Boolean {
        val element = styles[place.element].orEmpty()
        return element[place.part]?.get(place.prop.key) == null && shared.none { tone(element[it]?.get(place.prop.key)) == tone }
    }

    /** Every visible tone with the number of its places, the most used one first. Places in [hidden] do not count. */
    fun all(styles: Map<String, ElementStyle>, hidden: Set<String> = emptySet()): List<Pair<String, Int>> {
        val found = LinkedHashMap<String, Int>()
        each(styles) { tone, place -> if (hidden.isEmpty() || place.id !in hidden) found.merge(tone, 1, Int::plus) }
        return found.toList().sortedByDescending { it.second }
    }

    /** Every visible place with this [tone]. */
    fun places(styles: Map<String, ElementStyle>, tone: String): List<Place> = buildList {
        each(styles) { found, place -> if (found == tone) add(place) }
    }

    private fun each(styles: Map<String, ElementStyle>, use: (tone: String, place: Place) -> Unit) {
        for ((element, parts) in styles) for ((part, values) in parts) for ((key, value) in values) {
            val prop = props[key] ?: continue
            if (value.endsWith(CLEAR)) continue
            tone(value)?.let { use(it, Place(element, part, prop)) }
        }
    }

    /** Gives every place with [tone] the tone of [to]. [place] is where the user picked it, so it also takes the opacity. Places in [hidden] stay. */
    fun swap(styles: Map<String, ElementStyle>, tone: String, to: String, place: Place?, hidden: Set<String> = emptySet()): Map<String, ElementStyle> {
        val next = tone(to) ?: return styles
        val swapped = styles.mapValues { (name, element) ->
            if (element.values.none { part -> part.any { (key, value) -> key in keys && tone(value) == tone } }) element
            else element.mapValues { (partName, part) ->
                part.mapValues { (key, value) -> if (key in keys && tone(value) == tone && HiddenColors.id(name, partName, key) !in hidden) next + value.drop(TONE) else value }
            }
        }
        if (place == null) return swapped
        val element = styles[place.element].orEmpty()
        if (element[place.part]?.get(place.prop.key) == null && !stands(styles, place, tone)) return swapped
        val changed = swapped[place.element].orEmpty()
        return swapped + (place.element to changed + (place.part to changed[place.part].orEmpty() + (place.prop.key to to)))
    }
}
