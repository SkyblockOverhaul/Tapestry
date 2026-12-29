package net.sbo.tapestry.editor.menu.color

import net.sbo.weaveui.core.dom.Rect

private const val GAP = 2f

/** The inline style that places a popover of this size: below its [anchor], else above it, else at the bottom of the screen. */
internal fun popoverPlace(anchor: Rect, width: Float, height: Float, screenWidth: Float, screenHeight: Float): String {
    val left = anchor.x.coerceAtMost(screenWidth - width - GAP).coerceAtLeast(GAP)
    val side = when {
        anchor.bottom + GAP + height <= screenHeight - GAP -> "top: ${anchor.bottom + GAP}px"
        anchor.y - GAP - height >= GAP -> "bottom: ${screenHeight - anchor.y + GAP}px"
        else -> "bottom: ${GAP}px"
    }
    return "position: fixed; left: ${left}px; $side"
}
