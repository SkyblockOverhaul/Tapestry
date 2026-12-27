package net.sbo.tapestry.api.style

import net.sbo.tapestry.api.editor.EditorSettings

/**
 * The changed style values of one element: the key of a [StylePart], then the key of a [StyleProp], then the stored text. Only changes are
 * in here, everything else shows its default. Stored per element in [EditorSettings.styles].
 *
 * ```kotlin
 * val style: ElementStyle = mapOf("frame" to mapOf(StyleProp.RADIUS.key to "6"))
 * ```
 */
typealias ElementStyle = Map<String, Map<String, String>>
