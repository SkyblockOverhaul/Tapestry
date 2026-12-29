package net.sbo.tapestry.skyblock.scoreboard

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.style.ElementLook

/** The options of one section as the user set them. An unset one has its default from [net.sbo.tapestry.style.Looks.sectionPart]. */
internal class BoardStyle(private val look: ElementLook) {
    fun on(section: Section, prop: StyleProp, default: Boolean) = look.value(section.part, prop)?.let { it == "true" } ?: default

    fun text(section: Section, prop: StyleProp, default: String) = look.value(section.part, prop) ?: default

    fun number(section: Section, prop: StyleProp, default: Int) = look.length(section.part, prop) ?: default

    /** True when any option of this section besides its look is set. */
    fun changes(section: Section) = look.source[section.part]?.keys?.any { key -> eventOptions.any { it.key == key } } == true

    private companion object {
        val eventOptions = listOf(
            StyleProp.ALL_EVENTS, StyleProp.EVENT_GAPS, StyleProp.EVENT_PREFIX, StyleProp.EVENT_POWDER, StyleProp.TOGETHER, StyleProp.FLIGHT_LETTERS, StyleProp.EVENT_TAB, StyleProp.EVENT_VOTES
        )
    }
}
