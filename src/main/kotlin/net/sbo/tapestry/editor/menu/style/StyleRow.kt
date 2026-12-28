package net.sbo.tapestry.editor.menu.style

/**
 * One line of [styleRows].
 * @property styled Whether it has own values.
 * @property color The swatch. A click on it sets the main color of the line.
 */
internal class StyleRow(val key: String, val title: String, val shown: Boolean, val styled: Boolean, val color: String)
