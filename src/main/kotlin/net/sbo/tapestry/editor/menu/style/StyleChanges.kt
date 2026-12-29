package net.sbo.tapestry.editor.menu.style

import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.style.ElementStyle
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.pet.view.PetLooks
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.style.Looks

/** Tells which stored values really change a look. A layout can also hold values that equal the default. */
internal object StyleChanges {
    /** What a property shows without an own value. Null for the width of a bar, because without an own one it follows the frame. */
    fun base(target: EditorTarget, part: StylePart, prop: StyleProp, style: ElementStyle): String? {
        fun current(other: StyleProp) = style[part.key]?.get(other.key) ?: part.defaults[other]
        return when {
            follows(part, prop) -> null
            prop == StyleProp.PET_ENDLESS -> PetLooks.overflowXp(style).toString()
            prop == StyleProp.FILL_END -> StyleProp.color(Looks.shade(current(StyleProp.FILL)?.let(StyleProp::argb) ?: automatic(target)))
            prop == StyleProp.EDGE -> current(StyleProp.SLICE) ?: StyleProp.DEFAULT_SLICE.toString()
            else -> (if (part.key == PetLooks.LEVEL) PetLooks.levelBase(prop, style) else null) ?: part.defaults[prop]
        }
    }

    fun follows(part: StylePart, prop: StyleProp) = prop == StyleProp.WIDTH && part.key == Looks.BAR

    fun changed(target: EditorTarget, part: StylePart, prop: StyleProp, style: ElementStyle): Boolean {
        val stored = style[part.key]?.get(prop.key) ?: return false
        return !stored.equals(base(target, part, prop, style), ignoreCase = true)
    }

    fun changed(target: EditorTarget, part: StylePart, style: ElementStyle) = part.props.any { changed(target, part, it, style) }

    /** The same for a stored part by its key, also for the rows of the scoreboard and the tab list. A key without a part counts as unchanged. */
    fun changed(target: EditorTarget, key: String, style: ElementStyle) = key in style && part(target, key, style)?.let { changed(target, it, style) } == true

    /** The stored part with this key, also a row of the scoreboard or the tab list. Null when the element does not offer it. */
    fun part(target: EditorTarget, key: String, style: ElementStyle): StylePart? = when {
        key == Looks.ROWS -> Looks.sectionPart(null, emptyMap())
        TabList.isWidget(key) -> TabList.partOf(key, style[TabList.WIDGETS].orEmpty())
        else -> target.styleParts.firstOrNull { it.key == key }
            ?: Section.entries.firstOrNull { it.part == key }?.let { Looks.sectionPart(it, style[Looks.ROWS].orEmpty()) }
    }
}
