package net.sbo.tapestry.vanilla.experience

import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.IconStyle
import net.sbo.tapestry.style.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.img

/** What the custom experience bar and the custom experience level share. */
internal object ExperienceStyle {
    const val XP_COLOR = "#7ae848ff"
    const val LEVEL_COLOR = "#80ff20ff"
    private const val ICON = "tapestry:icons/stat/xp.svg"
    private const val ICON_OUTLINED = "tapestry:icons/stat/xp-outline.svg"

    /** The experience orb. The [text] beside it and the [font] size are like in [IconStyle.css]. */
    fun NodeBuilder.icon(look: ElementLook, color: String, text: String?, font: Int) {
        val size = look.length(Looks.NAME, StyleProp.ICON_SIZE) ?: Looks.ICON_SIZE
        val source = if (look.value(Looks.NAME, StyleProp.ICON_OUTLINE) == "true") ICON_OUTLINED else ICON
        img(source, className = "stat-icon", alt = "XP",
            style = "color: $color; " + look.css(Looks.NAME) + IconStyle.css(look, Looks.NAME, size, text, font))
    }
}
