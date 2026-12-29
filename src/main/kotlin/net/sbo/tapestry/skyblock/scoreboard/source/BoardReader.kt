package net.sbo.tapestry.skyblock.scoreboard.source

import net.sbo.tapestry.skyblock.pet.read.PetTexts

/** Understands the texts of menus, of the arrow in the hotbar and of the chat. Every function returns true when the [BoardMemory] changed. */
internal class BoardReader {
    /** The slayer the last chat line was about. The RNG meter in the next line does not name it. */
    private var slayer: SlayerKind? = null

    fun reads(title: String) = title in menus || title.endsWith("Accessory Bag Thaumaturgy") || accessories.matches(title) || SlayerKind.ofBoss(title) != null

    /** @param items The name and the lore of every item, without codes. */
    fun menu(memory: BoardMemory, title: String, items: List<Pair<String, List<String>>>): Boolean {
        val before = snapshot(memory)
        val kind = SlayerKind.ofBoss(title)
        for ((name, lore) in items) {
            when {
                kind != null -> slayer(memory, kind, lore)
                title == "Slayer" -> leaderboard(memory, lore)
                title == HOTM || title == HOTF -> spent(memory, title, name, lore)
                title == TUNING -> Unit
                title.endsWith("Thaumaturgy") -> {
                    if (lore.lastOrNull()?.startsWith("Power is selected") == true) memory.power = name
                    lore.firstNotNullOfOrNull(total::matchEntire)?.let { memory.accessoryPower = it.groupValues[1] }
                    tunings(lore, "Your tuning:")?.let { memory.tunings = it }
                }
                else -> bag(memory, lore)
            }
        }
        if (title == TUNING) memory.tunings = items.mapNotNull { (name, lore) ->
            val icon = tunedStat.matchEntire(name)?.groupValues?.get(1) ?: return@mapNotNull null
            lore.firstNotNullOfOrNull(tuned::find)?.let { it.groupValues[1] + icon }
        }
        return snapshot(memory) != before
    }

    private fun bag(memory: BoardMemory, lore: List<String>) {
        val power = lore.firstNotNullOfOrNull(selected::matchEntire) ?: return
        memory.power = power.groupValues[1].trim()
        lore.firstNotNullOfOrNull(magical::matchEntire)?.let { memory.accessoryPower = it.groupValues[1] }
        memory.tunings = tunings(lore, "Tuning:").orEmpty()
    }

    /** The lines below [head] up to the next empty one, or null without that head. */
    private fun tunings(lore: List<String>, head: String): List<String>? {
        val start = lore.indexOfFirst { it.trim() == head }
        if (start < 0) return null
        return lore.asSequence().drop(start + 1).takeWhile { it.isNotBlank() }.mapNotNull { tuning.find(it)?.let { match -> match.groupValues[1] + match.groupValues[2] } }.toList()
    }

    private fun slayer(memory: BoardMemory, kind: SlayerKind, lore: List<String>) {
        val head = lore.indexOfFirst { "XP to LVL" in it }
        if (head >= 0) lore.getOrNull(head + 1)?.let(progress::find)?.let { memory.slayerXp[kind.name] = number(it.groupValues[1]) }
        else if (lore.any { it.trim() == "Reached max level!" }) memory.slayerXp[kind.name] = maxOf(memory.slayerXp[kind.name] ?: 0L, kind.most)
        lore.firstNotNullOfOrNull(stored::find)?.let { memory.slayerMeter[kind.name] = number(it.groupValues[1]) }
    }

    private fun leaderboard(memory: BoardMemory, lore: List<String>) {
        for (line in lore) {
            val match = ranked.matchEntire(line.trim()) ?: continue
            val kind = SlayerKind.ofName(match.groupValues[1].removeSuffix("Slayer")) ?: SlayerKind.ofBoss(match.groupValues[1]) ?: continue
            memory.slayerXp[kind.name] = number(match.groupValues[2])
        }
    }

    /** The item that resets a tree lists what it gives back, which is all that was spent. */
    private fun spent(memory: BoardMemory, title: String, name: String, lore: List<String>) {
        if (name.startsWith("Reset")) (if (title == HOTM) mountain else forest).forEach { memory.spent[it] = 0L }
        for (line in lore) refund.matchEntire(line.trim())?.let { memory.spent[it.groupValues[2]] = number(it.groupValues[1]) }
    }

    fun arrow(memory: BoardMemory, name: String, lore: List<String>): Boolean {
        val left = lore.firstNotNullOfOrNull(remaining::find)?.let { number(it.groupValues[1]).toInt() } ?: return false
        if (memory.arrow == name && memory.arrows == left) return false
        memory.arrow = name
        memory.arrows = left
        return true
    }

    /** @param line Without codes. */
    fun chat(memory: BoardMemory, line: String): Boolean {
        val text = line.trim()
        val power = chosen.matchEntire(text) ?: set.matchEntire(text)
        val level = slayerLevel.matchEntire(text)
        val stored = meter.matchEntire(text)
        if (power == null && level == null && stored == null) return false
        val before = snapshot(memory)
        power?.let { memory.power = it.groupValues[1] }
        if (level != null) {
            slayer = SlayerKind.ofName(level.groupValues[1])
            val kind = slayer
            val left = level.groupValues[3]
            if (kind != null) memory.slayerXp[kind.name] = when {
                left.isNotEmpty() -> kind.before(level.groupValues[2].toInt(), number(left)) ?: 0L
                else -> maxOf(memory.slayerXp[kind.name] ?: 0L, kind.most) + SlayerKind.reward(quest)
            }
        } else stored?.let { match -> slayer?.let { memory.slayerMeter[it.name] = number(match.groupValues[1]) } }
        return snapshot(memory) != before
    }

    /** The line of the scoreboard with the current boss, because the chat does not say its tier. */
    var quest = ""

    private fun number(text: String) = PetTexts.number(text)?.toLong() ?: 0L

    private fun snapshot(memory: BoardMemory) =
        listOf(memory.power, memory.accessoryPower, memory.tunings, memory.slayerXp.toMap(), memory.slayerMeter.toMap(), memory.spent.toMap())

    private companion object {
        const val HOTM = "Heart of the Mountain"
        const val HOTF = "Heart of the Forest"
        const val TUNING = "Stats Tuning"
        const val NUMBER = """([\d,.]+[kKmMbB]?)"""
        val mountain = listOf("Mithril", "Gemstone", "Glacite")
        val forest = listOf("Forest", "Desert")
        val menus = setOf("Your Bags", "Slayer", TUNING, HOTM, HOTF)
        val accessories = Regex("""(?:\(\d+/\d+\) )?Accessory Bag""")
        val magical = Regex("""\s*(?:Accessory|Magical) Power: $NUMBER.*""")
        val total = Regex("""\s*Total: $NUMBER (?:Accessory|Magical) Power.*""")
        val selected = Regex("""\s*Selected Power: (.+)""")
        val tuning = Regex("""\+?$NUMBER(\S) \S""")
        val tunedStat = Regex("""(\S) .+""")
        val tuned = Regex("""You have: \S+ \+ $NUMBER""")
        val progress = Regex("""$NUMBER/""")
        val stored = Regex("""Stored Slayer XP: $NUMBER""")
        val ranked = Regex("""(.+?): $NUMBER.*""")
        val refund = Regex("""-\s*$NUMBER (\w+) (?:Powder|Whispers?).*""")
        val remaining = Regex("""Arrows Remaining: $NUMBER""")
        val chosen = Regex("""You selected the (.+?) power for your Accessory Bag!""")
        val set = Regex("""Your selected power was set to (.+?)!""")
        val slayerLevel = Regex("""(\w+) Slayer LVL (\d+) - (?:Next LVL in $NUMBER XP|LVL MAXED OUT)!""")
        val meter = Regex("""RNG Meter - $NUMBER Stored XP""")
    }
}
