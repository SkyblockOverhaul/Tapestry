package net.sbo.tapestry.editor.canvas

/** The colors of everything the editor draws over the HUD, as ARGB. The panel and the menus take theirs from editor.css. */
internal object EditorColors {
    val SELECTED = 0xccff584d.toInt()
    const val OUTLINE = 0x42ffffff
    const val HOVER = 0x64000000

    val LINK = 0xff70eba1.toInt()
    val GUIDE = 0xdc55ffdc.toInt()
    val SPACING = 0xf0ff5c8a.toInt()

    const val AREA = 0x2255ffdc

    const val CENTER_LINE = 0x40ffffff
    const val GRID_LINE = 0x14ffffff
    const val PICK_HOVER = 0x6655ffdc
    const val PICK_OFF = 0x66070e17
    const val SOURCE_OFF = 0x66070e17

    val INACTIVE_LINE = 0x99b6e8ed.toInt()
    const val INACTIVE_FILL = 0x2214283a
    const val INACTIVE_HOVER = 0x4414283a
}
