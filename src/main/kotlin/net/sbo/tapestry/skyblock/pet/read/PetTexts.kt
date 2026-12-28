package net.sbo.tapestry.skyblock.pet.read

import net.sbo.tapestry.skyblock.pet.data.PetTier
import net.sbo.tapestry.skyblock.pet.xp.SkillGain

/** Reads the texts Hypixel writes about pets. All patterns work on text without codes, colors come from [Tinted]. */
internal object PetTexts {
    private const val MAX_ATTRIBUTE = 10
    private const val NAME = """(?:\[[\d,]+(✦)] )?(.+?)(?: (✦))?"""
    private val listed = Regex("""\[Lvl ([\d,]+)] $NAME""")
    private val summoned = Regex("""You summoned your $NAME!""")
    private val despawned = Regex("""You despawned your $NAME!""")
    private val autopet = Regex("""Autopet equipped your \[Lvl ([\d,]+)] $NAME! VIEW RULE""")
    private val levelUp = Regex("""Your $NAME leveled up to level (\d+)!""")
    private val holding = Regex("""Your pet is now holding (.+?)\.""")
    private val added = Regex("""Successfully added (.+) to your pet menu!""")
    private val selected = Regex("""Selected pet: $NAME""")
    private val nextLevel = Regex("""Progress to Level (\d+): [\d.]+%""")
    private val tabXp = Regex("""\+?([\d,.]+[kKmMbB]?)(?:/[\d,.]+[kKmMbB]?)? XP(?: \([\d.]+%\))?""")
    private val menuXp = Regex("""([\d,.]+[kKmMbB]?)(/[\d,.]+[kKmMbB]?| XP)$""")
    private val taming = Regex("""Taming (\d+|[IVXL]+)(?:➜(\d+|[IVXL]+)|:.*)?""")
    private val claimed = Regex(""".*You claimed ([\d,]+) (\w+) XP from the Jerry Box!""")
    private val gift = Regex("""[A-Z ]+! \+([\d,]+) (\w+) XP gift with .*""")
    private val bloom = Regex("""\s*\+([\d,]+) (\w+) Experience""")
    private val upgraded = Regex("""\+\d+ (.+) Attribute (?:\(Level (\d+)\).*)""")
    private val switched = Regex("""(.+) is now (enabled|disabled)!""")
    private val attribute = Regex("""(.+?) ([IVXL]+)(?: \(\w+\))?""")
    private val crest = Regex("""Pet (?:Exp Boost|Growth): \+(\d+(?:\.\d+)?).*""")

    /** A line like `[Lvl 87] Griffin ✦` from the player list, a menu or a tooltip. */
    fun listed(line: Tinted) = listed.matchEntire(line.text)?.let { read(line, it, 1, 2) }

    fun summoned(line: Tinted) = summoned.matchEntire(line.text)?.let { read(line, it, null, 1) }

    fun despawned(line: Tinted) = despawned.matches(line.text)

    fun autopet(line: Tinted) = autopet.matchEntire(line.text)?.let { read(line, it, 1, 2) }

    fun selected(line: Tinted) = selected.matchEntire(line.text)?.let { read(line, it, null, 1) }

    fun levelUp(line: Tinted) = levelUp.matchEntire(line.text)?.let { read(line, it, 4, 1) }

    fun holding(line: Tinted): Tinted? {
        val name = holding.matchEntire(line.text)?.groups?.get(1) ?: return null
        return Tinted.of("§" + line.color(name.range.first) + name.value)
    }

    fun added(line: Tinted) = added.matchEntire(line.text)?.groupValues?.get(1)

    /** The level a pet has while its next one is this. */
    fun levelBefore(line: String) = nextLevel.matchEntire(line)?.groupValues?.get(1)?.toInt()?.minus(1)

    /** The XP text of the player list, within the current level. */
    fun tabXp(line: String) = tabXp.matchEntire(line)?.groupValues?.get(1)

    /** The XP text at the end of a line, and whether it counts from the current level. Without a goal behind it, it is the total. */
    fun menuXp(line: String) = menuXp.find(line)?.let { it.groupValues[1] to it.groupValues[2].startsWith('/') }

    fun taming(line: String) = taming.matchEntire(line.trim())?.let { level(it.groupValues[2].ifEmpty { it.groupValues[1] }) }

    /** Skill XP from a gift or the Jerry Box. */
    fun bonus(line: String) = (claimed.matchEntire(line) ?: gift.matchEntire(line))?.let(::gain)

    /** Skill XP from a LIL-SPLOSION. The line says no source, so ask only after the message for it. */
    fun bloom(line: String) = bloom.matchEntire(line)?.let(::gain)

    private fun gain(match: MatchResult) = number(match.groupValues[1])?.let { SkillGain(match.groupValues[2], it) }

    /** The name and the new level of an attribute that got shards. */
    fun upgraded(line: String): Pair<String, Int>? {
        val match = upgraded.matchEntire(line) ?: return null
        return match.groupValues[1] to if (line.endsWith("MAXED")) MAX_ATTRIBUTE else match.groupValues[2].toInt()
    }

    fun switched(line: String) = switched.matchEntire(line)?.let { it.groupValues[1] to (it.groupValues[2] == "enabled") }

    /** The name and level of an attribute in a menu, like `Battle Experience VII`. */
    fun attribute(line: String) = attribute.matchEntire(line)?.let { it.groupValues[1] to level(it.groupValues[2]) }

    fun crest(line: String) = crest.matchEntire(line.trim())?.groupValues?.get(1)?.toDoubleOrNull()

    /** A short number like `5.6k` is only roughly right. */
    fun exact(number: String) = number.last().isDigit()

    /** One unit of the last displayed digit. A rounded read must not replace a more precise menu value. */
    fun precision(text: String): Double {
        val decimals = text.dropLast(1).substringAfter('.', "").length
        return scale(text) / Math.pow(10.0, decimals.toDouble())
    }

    private fun scale(text: String) = when (text.lastOrNull()?.lowercaseChar()) {
        'k' -> 1e3
        'm' -> 1e6
        'b' -> 1e9
        else -> 1.0
    }

    fun number(text: String): Double? {
        val scale = scale(text)
        return (if (scale > 1.0) text.dropLast(1) else text).replace(",", "").toDoubleOrNull()?.times(scale)
    }

    fun level(text: String): Int = text.toIntOrNull() ?: roman(text)

    private fun roman(text: String): Int {
        val values = text.map { when (it) { 'I' -> 1; 'V' -> 5; 'X' -> 10; 'L' -> 50; else -> 0 } }
        return values.withIndex().sumOf { (i, value) -> if (value < values.getOrElse(i + 1) { 0 }) -value else value }
    }

    /** [name] is the group of the first star, the name and the second star follow it. */
    private fun read(line: Tinted, match: MatchResult, level: Int?, name: Int): PetRead {
        val start = match.groups[name + 1]?.range?.first ?: 0
        val star = match.groups[name] ?: match.groups[name + 2]
        return PetRead(match.groupValues[name + 1].trim(), PetTier.of(line.color(start)), level?.let { number(match.groupValues[it])?.toInt() },
            star?.let { line.color(it.range.first).toString() })
    }
}
