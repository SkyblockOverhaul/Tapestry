package net.sbo.tapestry.skyblock.pet.view

import java.util.Locale
import net.sbo.tapestry.skyblock.scoreboard.LineFormat

/** Writes the XP the way the user chose: `auto` has only the goal short, `short` everything and `full` nothing. */
internal class PetNumbers(private val mode: String) {
    fun pair(xp: Double, needed: Long) = amount(xp) + "/" + if (mode == "full") full(needed) else short(needed)

    fun amount(xp: Double) = if (mode == "short") short(xp.toLong()) else full(xp.toLong())

    private fun full(value: Long) = String.format(Locale.ROOT, "%,d", value)

    private fun short(value: Long) = LineFormat.compact(full(value))
}
