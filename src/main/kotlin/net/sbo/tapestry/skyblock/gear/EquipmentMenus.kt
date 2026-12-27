package net.sbo.tapestry.skyblock.gear

/**
 * Where the menus of Hypixel show the worn equipment. `/stats` has it in one column. `/equipment` opens pages with nine sets side by
 * side like the wardrobe: necklace, cloak, belt and gloves from top to bottom and a dye below each set. The lime one is worn.
 */
internal object EquipmentMenus {
    private const val SETS = 9
    private const val DYES = 36
    private const val WORN = "lime_dye"
    private val setsTitle = Regex("""(?:\(\d+/\d+\)\s*)?Equipment Sets""")
    private val statsTitles = listOf("Your Equipment", "Stats & Equipment")

    const val MIN_SLOTS = DYES + SETS

    val STATS = intArrayOf(10, 19, 28, 37)
    private val NOTHING = intArrayOf(-1, -1, -1, -1)

    fun isSets(title: String) = setsTitle.matches(title.trim())

    fun isStats(title: String) = statsTitles.any(title::startsWith)

    /** The column of the worn set from 0 to 8, or -1 when no set on this page is worn. [item] gives the item id of a slot. */
    fun wornSet(item: (Int) -> String) = (0 until SETS).firstOrNull { item(DYES + it) == WORN } ?: -1

    /** True once the page has its dyes. Before that a missing worn set means nothing. */
    fun loaded(item: (Int) -> String) = (0 until SETS).any { item(DYES + it).endsWith("_dye") }

    /** Necklace, cloak, belt and gloves of one column. Without a set all four are -1. That array is shared, so do not change it. */
    fun setSlots(set: Int) = if (set < 0) NOTHING else intArrayOf(set, set + SETS, set + 2 * SETS, set + 3 * SETS)

    /** Hypixel fills a free slot with a glass pane or an item that says so in its name. */
    fun placeholder(item: String, name: String) = item.endsWith("stained_glass_pane") || name.contains("Empty Equipment", true)
}
