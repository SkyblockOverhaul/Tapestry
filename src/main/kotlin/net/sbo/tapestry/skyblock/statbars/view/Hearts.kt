package net.sbo.tapestry.skyblock.statbars.view

import kotlin.math.roundToInt
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.skyblock.statbars.stat.Reading
import net.sbo.tapestry.style.ElementLook
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.time.GameClock
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img

/**
 * Health as a row of hearts like vanilla. Each heart is a share of the maximum and health above it adds golden hearts.
 * Pulse and flash are CSS animations, so they cost nothing while the hearts stay the same.
 * The flash is only part of a rebuild shortly after a loss, so it never lingers as invisible quads.
 */
internal object Hearts {
    private const val DEFAULT_COUNT = 10
    private const val DEFAULT_ROW = 10
    private const val DEFAULT_SIZE = 9
    private const val LOW_SHARE = 0.2f
    private const val FLASH_MS = 600L
    private const val PIXEL = "minecraft:textures/gui/sprites/hud/heart/"
    private const val VECTOR = "tapestry:icons/heart/"

    private var lastHealth = -1f

    /** Counts the losses. The overlay is keyed on it, so every loss starts the animation again. */
    private var flashes = 0

    private var flashAt = 0L

    /** The next value then does not count as a loss. */
    fun reset() {
        lastHealth = -1f
        flashAt = 0L
    }

    /** [row] is never longer than [count], so golden hearts go below and not out of the frame. [step] is the way from one heart to the next in GUI pixels. Neighbors overlap by one pixel at zero spacing, as in vanilla. */
    private class Layout(val count: Int, val row: Int, val size: Int, val step: Int)

    private fun layout(look: ElementLook): Layout {
        fun length(prop: StyleProp, fallback: Int) = look.length(Looks.HEARTS, prop) ?: fallback
        val size = length(StyleProp.HEART_SIZE, DEFAULT_SIZE)
        val count = length(StyleProp.HEART_COUNT, DEFAULT_COUNT)
        return Layout(count, minOf(length(StyleProp.HEART_ROW, DEFAULT_ROW), count), size,
            size - 1 + length(StyleProp.HEART_GAP, 0))
    }

    private fun rows(l: Layout, hearts: Int) = (hearts + l.row - 1) / l.row

    private fun width(l: Layout, hearts: Int) = (minOf(hearts, l.row) - 1) * l.step + l.size

    /** Frame width for one row of hearts with padding and outline. The room for an icon is not part of it. */
    fun frame(look: ElementLook): Int {
        val l = layout(look)
        return width(l, l.count) + StatTrack.inset(look)
    }

    /** Also compares the health with the last call to find a loss, so call it only from a rebuild. */
    fun NodeBuilder.render(reading: Reading, look: ElementLook) {
        val l = layout(look)
        val maximum = reading.maximum ?: 0f
        val share = if (maximum > 0f) (reading.current / maximum).coerceAtLeast(0f) else 0f
        val red = (minOf(share, 1f) * l.count * 2).roundToInt().coerceIn(if (reading.current > 0f) 1 else 0, l.count * 2)
        val golden = look.value(Looks.HEARTS, StyleProp.GOLDEN) != "false" && !reading.estimated && share > 1f
        val gold = if (golden) ((share - 1f) * l.count * 2).roundToInt().coerceIn(1, l.count * 2) else 0
        val goldHearts = (gold + 1) / 2
        val total = l.count + goldHearts
        val order = look.value(Looks.HEARTS, StyleProp.GOLDEN_PLACE)
        val above = if (order == "above") rows(l, goldHearts) else 0
        val over = order == "over"
        val rows = if (above > 0) above + rows(l, l.count) else rows(l, if (over) l.count else total)
        val pixel = look.value(Looks.HEARTS, StyleProp.HEART_STYLE) == "pixel"
        val base = if (pixel) PIXEL else VECTOR
        val ext = if (pixel) ".png" else ".svg"
        val empty = base + (if (pixel) "container" else "empty") + ext
        val now = GameClock.now()
        if (lastHealth >= 0f && reading.current < lastHealth) {
            flashes++
            flashAt = now
        }
        lastHealth = reading.current
        val pulse = look.value(Looks.HEARTS, StyleProp.PULSE) != "false" && share in 0f..LOW_SHARE && maximum > 0f
        val flash = look.value(Looks.HEARTS, StyleProp.FLASH) != "false" && flashAt != 0L && now - flashAt < FLASH_MS
        val room = "width: ${width(l, total)}px; height: ${(rows - 1) * l.step + l.size}px;"

        /** Golden hearts have the numbers after the red ones. Above the red ones their first row is the lowest, so a part of a row is on top. */
        fun place(i: Int): String {
            val g = i - l.count
            val column = if (g >= 0 && (over || above > 0)) g % l.row else i % l.row
            val row = when {
                g >= 0 && above > 0 -> above - 1 - g / l.row
                g >= 0 && over -> g / l.row
                else -> above + i / l.row
            }
            return "position: absolute; width: ${l.size}px; height: ${l.size}px; left: ${column * l.step}px; top: ${row * l.step}px;"
        }
        div(className = "hearts" + if (pulse) " pulse" else "", style = "position: relative; flex-shrink: 0; $room") {
            for (i in 0 until total) {
                val at = place(i)
                if (!over || i < l.count) img(empty, style = at)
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
            if (flash) div(className = "hearts-flash", style = "position: absolute; left: 0; top: 0; $room", key = flashes) {
                val white = base + (if (pixel) "container_blinking" else "flash") + ext
                for (i in 0 until if (over) l.count else total) img(white, style = place(i))
            }
        }
    }
}

internal fun NodeBuilder.hearts(reading: Reading, look: ElementLook) = with(Hearts) { render(reading, look) }

/** A larger own width of the frame wins. [beside] is the room of the icon left of the hearts in GUI pixels. */
internal fun heartsFrame(look: ElementLook, beside: Int) = maxOf(StatTrack.frameWidth(look), Hearts.frame(look) + beside)
