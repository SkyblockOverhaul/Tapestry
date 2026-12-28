package net.sbo.tapestry.editor.panel

import net.sbo.tapestry.editor.EditorPanel
import net.sbo.weaveui.core.dom.Element

/**
 * The place and size of the panel in GUI pixels. The title moves it and the four corners resize it. While that happens only the inline
 * style of the panel changes, so its content is not built again. The settings keep the place as a share of the free room, so it fits every
 * screen size.
 */
internal class PanelFrame(private val panel: EditorPanel) {
    private val screen get() = panel.screen
    var collapsed = false
    private var grip: Element? = null
    private var gripX = 0.0
    private var gripY = 0.0
    private var left = 0
    private var top = 0
    private var viewportWidth = 0
    private var viewportHeight = 0
    private var panelWidth = 0
    private var panelHeight = 0
    private var resizeX = 0
    private var resizeY = 0
    private val minWidth get() = minOf(222, screen.width - 12)
    private val minHeight get() = minOf(224, screen.height - 12)
    private val rangeX get() = (screen.width - panelWidth - 12).coerceAtLeast(0)
    private val rangeY get() = (screen.height - panelHeight - 12).coerceAtLeast(0)
    val position get() = "left: ${left}px; top: ${top}px;"
    val style get() = "${position} width: ${panelWidth}px; height: ${panelHeight}px;"
    val gripped get() = grip != null
    val outdated get() = viewportWidth != screen.width || viewportHeight != screen.height

    fun fit() {
        viewportWidth = screen.width
        viewportHeight = screen.height
        grip = null
        panelWidth = screen.settings.panelWidth.coerceIn(minWidth, screen.width - 12)
        panelHeight = screen.settings.panelHeight.coerceIn(minHeight, screen.height - 12)
        left = 6 + (rangeX * screen.settings.panelX.coerceIn(0f, 1f)).toInt()
        top = 6 + (rangeY * screen.settings.panelY.coerceIn(0f, 1f)).toInt()
    }

    /** The middle of the wider free side next to the panel, for a card with this [width]. */
    fun beside(width: Int): Int {
        val right = left + if (collapsed) 34 else panelWidth
        val middle = if (left >= screen.width - right) left / 2 else (right + screen.width) / 2
        return middle.coerceIn(width / 2, (screen.width - width / 2).coerceAtLeast(width / 2))
    }

    fun contains(x: Int, y: Int): Boolean {
        val w = if (collapsed) 34 else panelWidth
        val h = if (collapsed) 20 else panelHeight
        return x >= left && x < left + w && y >= top && y < top + h
    }

    /** Takes hold of a corner or the title. False when there is neither at this point. */
    fun grab(x: Double, y: Double): Boolean {
        val body = screen.root.document.body
        if (collapsed || !panel.covers(x.toInt(), y.toInt())) return false
        resizeX = edge(x - left, panelWidth)
        resizeY = edge(y - top, panelHeight)
        if (resizeX == 0 || resizeY == 0) {
            resizeX = 0
            resizeY = 0
            val title = body.querySelector("#grip") ?: return false
            if (!title.getBoundingClientRect().contains(x.toFloat(), y.toFloat())) return false
        }
        grip = body.querySelector("#panel") ?: return false
        gripX = x - left - if (resizeX > 0) panelWidth else 0
        gripY = y - top - if (resizeY > 0) panelHeight else 0
        return true
    }

    /** Which end of a side with [size] pixels lies within 11 pixels of [offset]: -1 the start, 1 the end, 0 none. */
    private fun edge(offset: Double, size: Int) = when {
        offset < 11 -> -1
        offset >= size - 11 -> 1
        else -> 0
    }

    private fun resize(node: Element, x: Int, y: Int) {
        val right = left + panelWidth
        val bottom = top + panelHeight
        val w = if (resizeX < 0) right - x.coerceIn(6, right - minWidth)
        else (x - left).coerceIn(minWidth, screen.width - left - 6)
        val h = if (resizeY < 0) bottom - y.coerceIn(6, bottom - minHeight)
        else (y - top).coerceIn(minHeight, screen.height - top - 6)
        if (w == panelWidth && h == panelHeight) return
        if (resizeX < 0) left = right - w
        if (resizeY < 0) top = bottom - h
        panelWidth = w
        panelHeight = h
        node.inlineStyle = style
    }

    fun drag(x: Double, y: Double): Boolean {
        val node = grip ?: return false
        if (resizeX != 0) {
            resize(node, (x - gripX).toInt(), (y - gripY).toInt())
            return true
        }
        val nextX = (x - gripX).toInt().coerceIn(6, rangeX + 6)
        val nextY = (y - gripY).toInt().coerceIn(6, rangeY + 6)
        if (nextX != left || nextY != top) {
            left = nextX
            top = nextY
            node.inlineStyle = style
        }
        return true
    }

    fun release(): Boolean {
        if (grip == null) return false
        grip = null
        val prefs = screen.settings
        screen.configure(prefs.copy(
            panelWidth = if (resizeX == 0) prefs.panelWidth else panelWidth,
            panelHeight = if (resizeY == 0) prefs.panelHeight else panelHeight,
            panelX = if (rangeX == 0) prefs.panelX else (left - 6f) / rangeX,
            panelY = if (rangeY == 0) prefs.panelY else (top - 6f) / rangeY
        ))
        return true
    }
}
