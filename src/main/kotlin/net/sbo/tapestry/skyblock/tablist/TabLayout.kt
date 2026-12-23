package net.sbo.tapestry.skyblock.tablist

/** Fills columns from top to bottom. A card never splits, so a card taller than a column gets its own. */
internal object TabLayout {
    /** Rows between two cards. */
    private const val GAP_ROWS = 1

    /** As few columns as [rows] allows, then as even in height as possible with that count. */
    fun balanced(heights: List<Int>, wide: Set<Int>, rows: Int): List<List<Int>> {
        val full = columns(heights, wide, rows)
        for (limit in 1 until rows) columns(heights, wide, limit).let { if (it.size == full.size) return it }
        return full
    }

    /** The card indices per column for cards of [heights] rows. A card in [wide] stays alone in its column. */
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
