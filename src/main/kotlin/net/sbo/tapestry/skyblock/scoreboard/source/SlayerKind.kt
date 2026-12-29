package net.sbo.tapestry.skyblock.scoreboard.source

/**
 * The slayers with the XP every level starts at.
 *
 * @property boss How the quest names it.
 */
internal enum class SlayerKind(val boss: String, private val levels: LongArray) {
    ZOMBIE("Revenant Horror", longArrayOf(5, 15, 200, 1_000, 5_000, 20_000, 100_000, 400_000, 1_000_000)),
    SPIDER("Tarantula Broodfather", longArrayOf(5, 25, 200, 1_000, 5_000, 20_000, 100_000, 400_000, 1_000_000)),
    WOLF("Sven Packmaster", longArrayOf(10, 30, 250, 1_500, 5_000, 20_000, 100_000, 400_000, 1_000_000)),
    ENDERMAN("Voidgloom Seraph", longArrayOf(10, 30, 250, 1_500, 5_000, 20_000, 100_000, 400_000, 1_000_000)),
    BLAZE("Inferno Demonlord", longArrayOf(10, 30, 250, 1_500, 5_000, 20_000, 100_000, 400_000, 1_000_000)),
    VAMPIRE("Riftstalker Bloodfiend", longArrayOf(20, 75, 240, 840, 2_400));

    fun level(xp: Long) = levels.count { xp >= it }

    /** The XP a player has who needs [left] more for the level after [level]. */
    fun before(level: Int, left: Long) = levels.getOrNull(level)?.minus(left)

    val most get() = levels.last()

    companion object {
        private val bossXp = longArrayOf(5, 25, 100, 500, 1_500)

        fun ofBoss(line: String) = entries.firstOrNull { line.contains(it.boss, true) }

        fun ofName(name: String) = entries.firstOrNull { it.name.equals(name.trim(), true) }

        /** The XP for a boss, from a quest line like `Revenant Horror V`. */
        fun reward(line: String): Long = bossXp.getOrElse(listOf("I", "II", "III", "IV", "V").indexOf(line.trim().substringAfterLast(' '))) { 0L }
    }
}
