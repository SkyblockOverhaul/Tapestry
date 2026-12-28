package net.sbo.tapestry.skyblock.pet.xp

import net.sbo.tapestry.skyblock.pet.data.Pet

/** The XP every pet had before its gains of the last seconds. The player list hangs behind by up to that much. */
internal class RecentGains(private val now: () -> Long) {
    private class Step(val at: Long, var before: Double)

    private val steps = HashMap<String, ArrayDeque<Step>>()

    fun clear() = steps.clear()

    fun forget(pet: Pet) {
        steps.remove(key(pet))
    }

    /** Call it with the pet as it was before the gain. */
    fun add(pet: Pet) {
        val queue = steps.getOrPut(key(pet)) { ArrayDeque() }
        queue.trim()
        queue += Step(now(), pet.xp)
    }

    /** The lowest XP the player list can still show for [pet]. */
    fun low(pet: Pet): Double {
        val queue = steps[key(pet)] ?: return pet.xp
        queue.trim()
        return minOf(queue.firstOrNull()?.before ?: pet.xp, pet.xp)
    }

    /** Moves the old values along when a read showed that all of them were off by the same amount. */
    fun shift(pet: Pet, by: Double) {
        steps[key(pet)]?.forEach { it.before += by }
    }

    private fun ArrayDeque<Step>.trim() {
        while (isNotEmpty() && now() - first().at > KEEP_MS) removeFirst()
    }

    private fun key(pet: Pet) = pet.uuid ?: pet.id

    private companion object {
        const val KEEP_MS = 5000L
    }
}
