package net.sbo.tapestry.skyblock.scoreboard

import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.PlayerScoreEntry
import net.minecraft.world.scores.PlayerTeam
import net.minecraft.world.scores.Scoreboard

/** Reads the lines of the server sidebar the way Minecraft orders them. */
internal object SidebarLines {
    private const val MAX_LINES = 15
    private val order = compareByDescending<PlayerScoreEntry> { it.value() }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.owner() }

    fun read(board: Scoreboard, objective: Objective): List<String> =
        board.listPlayerScores(objective).asSequence().filter { !it.isHidden }.sortedWith(order).take(MAX_LINES).map { entry ->
            clean(PlayerTeam.formatNameForTeam(board.getPlayersTeam(entry.owner()), entry.ownerName()).string)
        }.toList()

    fun clean(value: String): String = LineFormat.stripFormatting(value).trim()
}
