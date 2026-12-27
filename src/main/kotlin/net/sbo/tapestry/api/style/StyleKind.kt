package net.sbo.tapestry.api.style

/** How the value of a [StyleProp] is stored and which control the menu shows for it. */
enum class StyleKind {
    /** A whole number between [StyleProp.min] and [StyleProp.max] with a slider and a number field. */
    LENGTH,

    /** A color with the color picker, `#rrggbbaa` or `~rrggbbaa` for RGB. */
    COLOR,

    TOGGLE,

    /** One key of [StyleProp.choices] with one button per choice, or a dropdown for fonts. */
    CHOICE,

    /** A file name of the texture folder with the image picker. Empty is no image. */
    IMAGE,

    TEXT
}
