package net.sbo.tapestry.skyblock.statbars.stat

import java.text.NumberFormat
import java.util.Locale

/**
 * How much normal damage the player can take. Defense lowers it by the share `defense / (defense + 100)`, so every 100 Defense are worth
 * the health once more. The last result is kept, so equal values build no new text.
 */
internal class EffectiveHealth {
    private val numbers = NumberFormat.getIntegerInstance(Locale.US)
    private var health: Reading? = null
    private var defense = 0f
    private var result: Reading? = null

    fun of(health: Reading, defense: Float): Reading {
        result?.takeIf { this.health == health && this.defense == defense }?.let { return it }
        this.health = health
        this.defense = defense
        val factor = 1f + defense.coerceAtLeast(0f) / 100f
        val current = health.current * factor
        val maximum = health.maximum?.let { it * factor }
        val end = if (maximum == null || health.estimated) "" else "/" + numbers.format(maximum.toDouble())
        return Reading(numbers.format(current.toDouble()) + end, current, maximum, estimated = health.estimated).also { result = it }
    }

    fun clear() {
        health = null
        result = null
    }
}
