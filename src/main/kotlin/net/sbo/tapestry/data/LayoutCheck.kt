package net.sbo.tapestry.data

import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.element.HudOrder

internal val SCALES = 0.5f..5f

/**
 * Brings a place into the range the file allows. A host or another mod may hand over any number, and one bad value would make the whole file
 * count as broken with the next start.
 */
internal fun HudLayout.fitted(): HudLayout {
    if (runCatching { check() }.isSuccess) return this
    fun Float.finite(fallback: Float) = if (isFinite()) this else fallback
    return copy(
        offsetX = offsetX.finite(0f), offsetY = offsetY.finite(0f), scale = scale.finite(1f).coerceIn(SCALES),
        opacity = opacity.finite(1f).coerceIn(0f, 1f), width = width.finite(0f), height = height.finite(0f),
        layer = layer.coerceIn(HudOrder.RANGE),
        overrides = overrides.mapValues { it.value.fitted() }
    )
}

/** Checks a place that comes from a file or another player before the game uses it. Throws when a number is missing or out of range. */
internal fun HudLayout.check() {
    requireNotNull(anchor)
    require(offsetX.isFinite() && offsetY.isFinite() && width.isFinite() && height.isFinite())
    require(scale in SCALES && opacity in 0f..1f && layer in HudOrder.RANGE)
    overrides.values.forEach(HudLayout::check)
}
