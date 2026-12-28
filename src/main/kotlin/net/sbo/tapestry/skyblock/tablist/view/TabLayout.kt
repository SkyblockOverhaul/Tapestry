package net.sbo.tapestry.skyblock.tablist.view

/** Fills columns from top to bottom. A card never splits, so a card taller than a column gets its own. */
internal object TabLayout {
    private const val GAP_ROWS = 1
    private const val MAX_SPREAD = 6f
    private const val MAX_GROW = 40f

    /** How a column gets the height of the tallest one. A much shorter column stays [SHORT], a stretched card would be mostly empty. */
    enum class Fill { SPREAD, GROW, SHORT }

    /** Wider gaps keep the last cards of two columns in line, so they come first. [missing] is in GUI pixels. */
    fun fill(missing: Float, cards: Int): Fill = when {
        cards > 1 && missing <= MAX_SPREAD * (cards - 1) -> Fill.SPREAD
        missing <= MAX_GROW -> Fill.GROW
        else -> Fill.SHORT
    }

    /** Uses as few columns as possible and makes them as even in height as that count allows. Heights count lines, [wide] cards stay alone. */
    fun balanced(heights: List<Int>, wide: Set<Int>, rows: Int): List<List<Int>> {
        val full = columns(heights, wide, rows)
        for (limit in 1 until rows) columns(heights, wide, limit).let { if (it.size == full.size) return it }
        return full
    }

    /** Returns the card indices of each column. Only a single card may be taller than [rows]. */
    fun columns(heights: List<Int>, wide: Set<Int>, rows: Int): List<List<Int>> {
        val result = ArrayList<List<Int>>()
        var column = ArrayList<Int>()
        var used = 0
        fun close() {
            if (column.isNotEmpty()) result += column
            column = ArrayList()
            used = 0
        }
        for ((index, height) in heights.withIndex()) {
            if (index in wide) {
                close()
                result += listOf(index)
                continue
            }
            if (used > 0 && used + GAP_ROWS + height > rows) close()
            used += height + if (used > 0) GAP_ROWS else 0
            column += index
        }
        close()
        return result
    }
}
