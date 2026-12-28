package net.sbo.tapestry.data

import net.sbo.tapestry.api.style.ElementStyle

/** Moves stored style values whose part or property has another name today. A layout without old names comes back as the same object. */
internal object StyleUpgrade {
    private const val PET = "tapestry:pet"
    private const val PET_NAME = "petName"
    private const val PET_LEVEL = "petLevel"

    /** The level of the pet was a part of its name. */
    private val level = mapOf("showLevel" to "musicLine", "petEndless" to "petEndless", "petLevelColor" to "color")

    fun of(styles: Map<String, ElementStyle>): Map<String, ElementStyle> {
        val pet = styles[PET] ?: return styles
        val name = pet[PET_NAME] ?: return styles
        val moved = name.filterKeys { it in level }.mapKeys { level.getValue(it.key) }
        if (moved.isEmpty()) return styles
        return styles + (PET to pet + (PET_NAME to name - level.keys) + (PET_LEVEL to moved + pet[PET_LEVEL].orEmpty()))
    }
}
