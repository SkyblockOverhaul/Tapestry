package net.sbo.tapestry.skyblock.pet.read

import net.sbo.tapestry.skyblock.pet.PetTracker
import net.sbo.tapestry.skyblock.pet.data.PetCatalog

/** The Pet widget of the player list: the pet, sometimes its item, and its XP, each on an own line below the title. */
internal class PetTab(private val tracker: PetTracker) {
    /** True when the last read came too early to count, see [PetTracker.tab]. */
    var late = false
        private set

    /** Reads the lines of the whole player list. */
    fun read(lines: List<Tinted>): PetWidget {
        late = false
        for (line in lines) PetTexts.taming(line.text)?.let(tracker::taming)
        val title = lines.indexOfFirst { it.text.trim() == "Pet:" }
        if (title < 0) return PetWidget.MISSING
        val first = lines.getOrNull(title + 1)?.trimmed() ?: return PetWidget.MISSING
        if (first.text == "No pet selected") {
            if (tracker.tabCounts) tracker.none()
            return PetWidget.FULL
        }
        val read = PetTexts.listed(first) ?: return PetWidget.MISSING
        val second = lines.getOrNull(title + 2)?.trimmed()
        val bare = second == null || xp(second) == null
        val last = (if (bare) lines.getOrNull(title + 3)?.trimmed() else second)?.let(::xp) ?: return PetWidget.MISSING
        late = tracker.tab(read, if (bare) second?.let { PetCatalog.itemId(it.coded()) } else null, last.takeIf { it != MAXED })
        return if (last == MAXED) PetWidget.BARE else PetWidget.FULL
    }

    private fun xp(line: Tinted) = if (line.text == MAXED) MAXED else PetTexts.tabXp(line.text)

    private companion object {
        const val MAXED = "MAX LEVEL"
    }
}
