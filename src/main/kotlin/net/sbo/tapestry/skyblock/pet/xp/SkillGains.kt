package net.sbo.tapestry.skyblock.pet.xp

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import net.sbo.tapestry.skyblock.pet.read.PetTexts

/**
 * Reads skill XP from the action bar, like `+12.5 Combat (1,234/5,000)`. The server repeats a text for a while and leaves out messages when
 * many come at once. So the difference to the last total counts and not the number behind the plus. The total has no decimals, therefore the
 * lost part is guessed until [correct] knows better.
 */
internal class SkillGains(private val now: () -> Long) {
    /** [part] is what the total hides behind its rounding, from 0 to almost 1. */
    private class Total(var current: Double, val needed: Double, var part: Double)

    private val totals = HashMap<String, Total>()
    private val percents = HashMap<String, String>()

    /** The gains of a skill in tenths to the time they came last. */
    private val steps = HashMap<String, HashMap<Int, Long>>()

    fun forget() {
        totals.clear()
        percents.clear()
        steps.clear()
    }

    /** Null when the text has no skill XP or nothing new. */
    fun read(text: String): SkillGain? {
        if ('+' !in text) return null
        val match = pattern.find(text) ?: return null
        val (shown, skill, percent, current, needed) = match.destructured
        val gained = PetTexts.number(shown) ?: return null
        if (percent.isNotEmpty()) return if (percents.put(skill, match.value) == match.value) null else SkillGain(skill, gained)
        remember(skill, gained)
        val next = Total(PetTexts.number(current) ?: return null, PetTexts.number(needed) ?: return null, HALF)
        val last = totals.put(skill, next) ?: return SkillGain(skill, gained)
        val change = if (next.needed == last.needed) next.current - last.current else last.needed - last.current + next.current
        if (change < 0.0) return SkillGain(skill, gained)
        next.part = last.part
        if (change == 0.0) return null
        val amount = if (abs(change - gained) <= ROUNDED) gained else sum(skill, change) ?: change
        next.part = (last.part + amount - change).coerceIn(0.0, ALMOST)
        return SkillGain(skill, change + next.part - last.part)
    }

    /** Counts XP that came with a chat message, so the next total does not bring it again. */
    fun add(skill: String, amount: Double) {
        totals[skill]?.let { it.current += amount }
    }

    /** Moves the hidden part after an exact read of the pet showed that the guess was off by [missing]. */
    fun correct(skill: String, missing: Double) {
        if (abs(missing) >= 1.0) return
        totals[skill]?.let { it.part = (it.part + missing).coerceIn(0.0, ALMOST) }
    }

    private fun remember(skill: String, gained: Double) {
        val known = steps.getOrPut(skill) { HashMap() }
        known[(gained * TENTHS).roundToInt()] = now()
        if (known.size > STEPS) known.minByOrNull { it.value }?.let { known.remove(it.key) }
    }

    /**
     * The exact XP of several gains that came as one. It adds up recent gains and only answers when a single sum fits the rounded
     * [change]. Every bit of the arrays stands for one sum in tenths.
     */
    private fun sum(skill: String, change: Double): Double? {
        if (change > MAX_CHANGE) return null
        val known = steps[skill] ?: return null
        val now = now()
        known.values.removeIf { now - it > STEP_MS }
        val from = (floor((change - 1.0) * TENTHS).toInt() + 1).coerceAtLeast(1)
        val until = ceil((change + 1.0) * TENTHS).toInt()
        var sums = LongArray(until / Long.SIZE_BITS + 1)
        sums[0] = 1L
        var found = 0
        repeat(STEPS) {
            val more = LongArray(sums.size)
            for (step in known.keys) if (step > 0) add(sums, step, more)
            for (sum in from until until) if (sum != found && more[sum / Long.SIZE_BITS] ushr sum and 1L != 0L) {
                if (found != 0) return null
                found = sum
            }
            sums = more
        }
        return if (found == 0) null else found / TENTHS
    }

    /** Adds every sum of [from] plus one more [step] to [into]. Sums past the end get lost. */
    private fun add(from: LongArray, step: Int, into: LongArray) {
        val words = step / Long.SIZE_BITS
        val bits = step % Long.SIZE_BITS
        for (i in words until into.size) {
            var word = from[i - words] shl bits
            if (bits > 0 && i > words) word = word or (from[i - words - 1] ushr Long.SIZE_BITS - bits)
            into[i] = into[i] or word
        }
    }

    private companion object {
        val pattern = Regex("""\+([\d,.]+) ([A-Z][a-z]+) \((?:([\d.]+)%|([\d,.]+)/([\d,.]+[kKmMbB]?))\)""")
        const val HALF = 0.5
        const val ALMOST = 0.999
        const val ROUNDED = 1.0000001
        const val TENTHS = 10.0
        const val STEPS = 12
        const val STEP_MS = 600_000L
        const val MAX_CHANGE = 400.0
    }
}
