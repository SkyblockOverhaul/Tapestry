package net.sbo.tapestry.skyblock.statbars.stat

/**
 * One value of a stat as the action bar showed it.
 *
 * @property current Health can be above [maximum] through absorption.
 * @property overflow The part of [current] that is Overflow Mana. Only the merged Mana bar has one.
 * @property estimated True when the server sent no maximum and [maximum] is the highest value of the session.
 */
internal data class Reading(
    val text: String,
    val current: Float,
    val maximum: Float?,
    val overflow: Float = 0f,
    val estimated: Boolean = false
)
