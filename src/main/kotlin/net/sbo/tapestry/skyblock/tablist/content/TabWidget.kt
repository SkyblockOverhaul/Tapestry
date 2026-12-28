package net.sbo.tapestry.skyblock.tablist.content

/** A title line like `Area: Hub` and the indented lines below it. [key] is its name in the layout, see [TabContent.key]. */
internal class TabWidget(val key: String, val title: TabLine) {
    val lines = ArrayList<TabLine>()
}
