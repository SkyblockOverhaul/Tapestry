package net.sbo.tapestry.skyblock.statbars.view

/** Notices when no stat arrives for a while. That happens when another mod drops the message before Minecraft handles it. */
internal class StatAlarm {
    private var since: Int? = null
    private var told = false

    /** Returns true once per game start. [found] is the tick of the last stat. */
    fun due(tick: Int, found: Int?): Boolean {
        if (told) return false
        val start = found ?: since ?: tick.also { since = it }
        told = tick - start >= PATIENCE
        return told
    }

    fun reset() {
        since = null
    }

    companion object {
        const val PATIENCE = 600
        const val TEXT = "Tapestry finds no stats in the action bar. Another mod may remove them first. Look there for an option that hides or replaces the action bar."
    }
}
