package net.sbo.tapestry.skyblock.pet.xp

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SkillGainsTest {
    private val gains = SkillGains { 0L }

    @Test
    fun countsARepeatedTextOnce() {
        assertEquals(12.5, gains.read("+12.5 Combat (1,000/5,000)")?.amount)
        assertNull(gains.read("+12.5 Combat (1,000/5,000)"))
        assertEquals(12.5, gains.read("5,000 HP   +12.5 Combat (1,013/5,000)   300 Mana")!!.amount, 0.001)
    }

    @Test
    fun countsMissedMessages() {
        gains.read("+10 Combat (1,000/5,000)")
        assertEquals(30.0, gains.read("+10 Combat (1,030/5,000)")!!.amount, 0.001)
    }

    @Test
    fun findsTheOnlySumOfSeveralGains() {
        gains.read("+3.1 Combat (1,000/50,000)")
        assertEquals(6.2, gains.read("+3.1 Combat (1,006/50,000)")!!.amount, 0.001)
        gains.read("+12.5 Mining (1,000/50,000)")
        assertEquals(37.5, gains.read("+12.5 Mining (1,037/50,000)")!!.amount, 0.001)
        assertEquals(500.0, gains.read("+12.5 Mining (1,537/50,000)")!!.amount, 0.001)
    }

    @Test
    fun addsUpManyGainsInAShortTime() {
        val steps = listOf(3.1, 4.7, 5.3, 6.9, 8.2, 9.4, 11.6, 12.8, 14.3, 17.5, 19.9)
        var best = Long.MAX_VALUE
        repeat(60) { round ->
            val gains = SkillGains { 0L }
            var xp = 1_000.0
            for (step in steps) {
                xp += step
                gains.read("+$step Combat (${xp.toLong()}/500,000)")
            }
            val text = "+3.1 Combat (${xp.toLong() + 90 + round}/500,000)"
            val start = System.nanoTime()
            gains.read(text)
            best = minOf(best, System.nanoTime() - start)
        }
        assertTrue(best < 300_000L) { "It took ${best / 1000} us" }
    }

    /** The old way with sets of sums as the measure for the bits. */
    @Test
    fun findsTheSameSumsAsWithSets() {
        val random = Random(7)
        repeat(300) {
            val gains = SkillGains { 0L }
            val steps = List(random.nextInt(1, 5)) { random.nextInt(11, 400) / 10.0 }
            var xp = 1_000L
            for (step in steps) {
                xp += 1_000L
                gains.read("+$step Combat ($xp/900,000)")
            }
            val change = random.nextLong(2, 400)
            val shown = steps.last()
            if (abs(change - shown) <= 1.0) return@repeat
            val sum = slowSum(steps, change.toDouble()) ?: change.toDouble()
            val expected = change + (0.5 + sum - change).coerceIn(0.0, 0.999) - 0.5
            assertEquals(expected, gains.read("+$shown Combat (${xp + change}/900,000)")!!.amount, 1e-6) { "$steps for $change" }
        }
    }

    private fun slowSum(steps: List<Double>, change: Double): Double? {
        val tenths = steps.map { (it * 10).roundToInt() }.toSet()
        var sums = setOf(0)
        val found = HashSet<Int>()
        repeat(12) {
            sums = sums.flatMap { sum -> tenths.map { sum + it } }.filter { it < (change + 1.0) * 10 }.toSet()
            sums.filterTo(found) { it > (change - 1.0) * 10 }
        }
        return found.singleOrNull()?.div(10.0)
    }

    @Test
    fun countsAcrossALevel() {
        gains.read("+10 Combat (4,990/5,000)")
        assertEquals(20.0, gains.read("+20 Combat (10/7,500)")!!.amount, 0.001)
    }

    @Test
    fun leavesOutChatXp() {
        gains.read("+10 Combat (1,000/5,000)")
        gains.add("Combat", 500.0)
        assertEquals(10.0, gains.read("+10 Combat (1,510/5,000)")!!.amount, 0.001)
    }

    @Test
    fun readsPercents() {
        assertEquals(5.0, gains.read("+5 Mining (12.3%)")?.amount)
        assertNull(gains.read("+5 Mining (12.3%)"))
        assertNull(gains.read("+5 Defense"))
    }
}
