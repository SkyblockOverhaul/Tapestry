package net.sbo.tapestry.editor.history

/**
 * What one stat shows. Only copying a style between stats changes it together with the styles.
 *
 * @property format The name of its mode, or null for the default.
 * @property nameless True while its label is hidden.
 */
internal data class StatShow(val stat: String, val format: String?, val nameless: Boolean)
