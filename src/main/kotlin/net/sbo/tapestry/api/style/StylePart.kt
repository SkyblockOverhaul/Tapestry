package net.sbo.tapestry.api.style

/**
 * One stylable part of an element, like its frame or its text. The menu shows a tab per part and a row per property.
 *
 * ```kotlin
 * StylePart("frame", "Frame", linkedMapOf(StyleProp.PADDING to "4", StyleProp.BACKGROUND to "#0e0e10c7"))
 * ```
 *
 * @property key The key of the part in an [ElementStyle]. It must never change. Copy style matches parts of two elements by it.
 * @property defaults The offered properties with the value shown while a property is unset, in the order of the rows. An empty text means
 *   the element picks the value itself.
 * @param titles Renames a property for this part, like Background as Track on a bar.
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
