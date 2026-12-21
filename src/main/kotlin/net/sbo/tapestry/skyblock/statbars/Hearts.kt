package net.sbo.tapestry.skyblock.statbars

import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.skyblock.ElementLook
import net.sbo.tapestry.skyblock.Looks
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import kotlin.math.roundToInt

/**
 * Health as a row of hearts like vanilla: whole and half hearts, each heart a share of the maximum.
 * Health above the maximum adds golden hearts after the red ones. Rows wrap after the per row count.
 * Pixel hearts use the vanilla sprites, vector hearts the SVGs in `tapestry:icons/heart`.
 * Neighbor hearts overlap by one pixel at zero spacing, as in vanilla.
 * Pulse and flash are CSS animations, they cost nothing while the hearts stay the same.
 * The flash overlay is only part of a rebuild shortly after the health dropped, so it never lingers as invisible quads.
 */
internal object Hearts {
    private const val DEFAULT_COUNT = 10
    private const val DEFAULT_ROW = 10
    private const val DEFAULT_SIZE = 9
    private const val LOW_SHARE = 0.2f
    private const val FLASH_NANOS = 600_000_000L
    private const val FRAME_PADDING = 8

    private const val PIXEL = "minecraft:textures/gui/sprites/hud/heart/"
    private const val VECTOR = "tapestry:icons/heart/"

    private var lastHealth = -1f
    private var flashes = 0
    private var flashAt = 0L

    fun reset() {
        lastHealth = -1f
        flashAt = 0L
    }

    private class Layout(val count: Int, val row: Int, val size: Int, val step: Int)

    private fun layout(look: ElementLook): Layout {
        fun length(prop: StyleProp, fallback: Int) = look.value(Looks.HEARTS, prop)?.toIntOrNull()?.coerceIn(prop.min, prop.max) ?: fallback
        val size = length(StyleProp.HEART_SIZE, DEFAULT_SIZE)
        return Layout(length(StyleProp.HEART_COUNT, DEFAULT_COUNT), length(StyleProp.HEART_ROW, DEFAULT_ROW), size,
            size - 1 + length(StyleProp.HEART_GAP, 0))
    }

    private fun width(l: Layout, hearts: Int) = (minOf(hearts, l.row) - 1) * l.step + l.size

    /** Frame width so one row of hearts fits beside [beside] px of icon. */
    fun frame(look: ElementLook): Int {
        val l = layout(look)
        val padding = look.value(Looks.FRAME, StyleProp.PADDING)?.toIntOrNull()?.coerceIn(StyleProp.PADDING.min, StyleProp.PADDING.max)
            ?.times(2) ?: FRAME_PADDING
        val border = (look.value(Looks.FRAME, StyleProp.BORDER_WIDTH)?.toIntOrNull() ?: 0) * 2
        return width(l, l.count) + padding + border
    }

    fun NodeBuilder.render(reading: Reading, look: ElementLook) {
        val l = layout(look)
        val maximum = reading.maximum ?: 0f
        val share = if (maximum > 0f) (reading.current / maximum).coerceAtLeast(0f) else 0f
        val red = (minOf(share, 1f) * l.count * 2).roundToInt().coerceIn(if (reading.current > 0f) 1 else 0, l.count * 2)
        val golden = look.value(Looks.HEARTS, StyleProp.GOLDEN) != "false" && !reading.estimated && share > 1f
        val gold = if (golden) ((share - 1f) * l.count * 2).roundToInt().coerceIn(1, l.count * 2) else 0
        val goldHearts = (gold + 1) / 2
        val total = l.count + goldHearts
        val rows = (total + l.row - 1) / l.row
        val pixel = look.value(Looks.HEARTS, StyleProp.HEART_STYLE) == "pixel"
        val base = if (pixel) PIXEL else VECTOR
        val ext = if (pixel) ".png" else ".svg"
        val empty = base + (if (pixel) "container" else "empty") + ext
        val now = System.nanoTime()
        if (lastHealth >= 0f && reading.current < lastHealth) {
            flashes++
            flashAt = now
        }
        lastHealth = reading.current
        val pulse = look.value(Looks.HEARTS, StyleProp.PULSE) != "false" && share in 0f..LOW_SHARE && maximum > 0f
        val flash = look.value(Looks.HEARTS, StyleProp.FLASH) != "false" && flashAt != 0L && now - flashAt < FLASH_NANOS
        val box = "position: relative; flex-shrink: 0; width: ${width(l, total)}px; height: ${(rows - 1) * l.step + l.size}px;"
        val overlay = "position: absolute; left: 0; top: 0; width: ${width(l, total)}px; height: ${(rows - 1) * l.step + l.size}px;"
        val icon = "position: absolute; width: ${l.size}px; height: ${l.size}px;"
        div(className = "hearts" + if (pulse) " pulse" else "", style = box) {
            for (i in 0 until total) {
                val at = icon + " left: ${i % l.row * l.step}px; top: ${i / l.row * l.step}px;"
                img(empty, style = at)
                val fill = if (i < l.count) {
                    when {
                        red >= i * 2 + 2 -> "full"
                        red == i * 2 + 1 -> "half"
                        else -> null
                    }
                } else {
                    val g = i - l.count
                    if (gold >= g * 2 + 2) "full" else "half"
                }
                if (fill != null) {
                    val name = if (i < l.count) fill else (if (pixel) "absorbing_" else "golden_") + fill
                    img(base + name + ext, style = at)
                }
            }
            if (flash) div(className = "hearts-flash", style = overlay, key = flashes) {
                val white = base + (if (pixel) "container_blinking" else "flash") + ext
                for (i in 0 until total) img(white, style = icon + " left: ${i % l.row * l.step}px; top: ${i / l.row * l.step}px;")
            }
        }
    }
}

/** The hearts of Health in place of the bar. */
internal fun NodeBuilder.hearts(reading: Reading, look: ElementLook) = with(Hearts) { render(reading, look) }

/** Frame width with hearts. The frame keeps its own width when that is larger. [beside] is the room of the icon. */
internal fun heartsFrame(look: ElementLook, beside: Int): Int {
    val frame = look.value(Looks.FRAME, StyleProp.WIDTH)?.toIntOrNull()?.coerceIn(StyleProp.WIDTH.min, StyleProp.WIDTH.max) ?: 90
    return maxOf(frame, Hearts.frame(look) + beside)
}
