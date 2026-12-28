package net.sbo.tapestry.skyblock.tablist.content

internal class TabPeople(var title: TabLine) {
    val lines = ArrayList<TabLine>()

    /** The players the server only counts in a line of its own. */
    var unlisted = 0

    val members: List<List<TabLine>>
        get() {
            val result = ArrayList<ArrayList<TabLine>>()
            for (line in lines) {
                val detail = line.indented && ':' in line.text && TabContent.level(line) == 0
                if (detail && result.isNotEmpty()) result.last() += line else result += arrayListOf(line)
            }
            return result
        }

    /** Everyone in the lobby. Hypixel lists 38 players at most, only the heading counts all of them. */
    val total get() = maxOf(members.size + unlisted, count.find(title.text)?.groupValues?.get(1)?.toIntOrNull() ?: 0)

    private companion object {
        val count = Regex("""\((\d+)\)$""")
    }
}
