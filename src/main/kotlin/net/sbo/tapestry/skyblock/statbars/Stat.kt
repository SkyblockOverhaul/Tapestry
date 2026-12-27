package net.sbo.tapestry.skyblock.statbars

/**
 * The five stats of the action bar. Arrays of stats follow this order and the names are stored in the layout.
 *
 * @property symbol The glyph Hypixel uses. It is the alt text of the icon.
 */
internal enum class Stat(val title: String, val color: String, val symbol: String) {
    HEALTH("Health", "#ff6868", "❤"),
    DEFENSE("Defense", "#68db75", "❈"),
    MANA("Mana", "#55dfff", "✎"),
    OVERFLOW("Overflow Mana", "#38aaa9", "ʬ"),
    VITALITY("Vitality", "#ff9595", "♨");

    val icon = "tapestry:icons/stat/" + name.lowercase() + ".svg"
    val outlined = "tapestry:icons/stat/" + name.lowercase() + "-outline.svg"
}
