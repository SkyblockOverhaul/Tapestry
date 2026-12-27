package net.sbo.tapestry.style

import net.sbo.tapestry.api.style.StyleProp

internal fun MutableMap<StyleProp, String>.withImage() = apply {
    this[StyleProp.IMAGE] = ""
    this[StyleProp.IMAGE_MODE] = "stretch"
    this[StyleProp.IMAGE_X] = StyleProp.CENTER.toString()
    this[StyleProp.IMAGE_Y] = StyleProp.CENTER.toString()
    this[StyleProp.SLICE] = StyleProp.DEFAULT_SLICE.toString()
    this[StyleProp.EDGE] = ""
    this[StyleProp.SLICE_FILL] = "true"
    this[StyleProp.SMOOTH] = "false"
}
