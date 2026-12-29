package net.sbo.tapestry.skyblock

import net.minecraft.network.chat.Component
import net.sbo.tapestry.skyblock.tablist.content.TabLine
import net.sbo.tapestry.skyblock.text.ColorCodes
import net.sbo.tapestry.style.IconStyle
import net.sbo.tapestry.style.Rainbow
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.span

/**
 * Hypixel puts its icons on private use characters that only its resource pack can draw, as 7 pixel glyphs.
 * Beside a smooth font the known ones become own SVG icons in the color of the text. Any other character stays with the pack.
 */
internal object ServerIcons {
    const val AUTO = "auto"
    private const val FOLDER = "tapestry:icons/"

    private val icons = buildMap {
        fun icon(path: String, vararg codes: Int) = codes.forEach { put(it.toChar(), "$FOLDER$path.svg") }
        icon("stat/health", 0xE000, 0xE010)
        icon("stat/defense", 0xE008, 0xE080)
        icon("stat/overflow", 0xE017)
        icon("stat/vitality", 0xE028)
        icon("stat/mana", 0xE029, 0x2726)
        icon("glyph/attack_speed", 0xE001, 0xE050)
        icon("glyph/ability_damage", 0xE002)
        icon("glyph/intelligence", 0xE003)
        icon("glyph/cold", 0xE006, 0xE07A)
        icon("glyph/crit_damage", 0xE007)
        icon("glyph/fear", 0xE00A, 0xE082)
        icon("glyph/ferocity", 0xE00B)
        icon("glyph/fishing_speed", 0xE00C)
        icon("glyph/strength", 0xE00D)
        icon("glyph/health_regen", 0xE011)
        icon("glyph/heat", 0xE012, 0xE07C)
        icon("glyph/pet_growth", 0xE013)
        icon("glyph/mending", 0xE014)
        icon("glyph/mining_speed", 0xE015)
        icon("glyph/mining_spread", 0xE016)
        icon("glyph/pest", 0xE018, 0xE019, 0xE07F)
        icon("glyph/magic_find", 0xE01A)
        icon("glyph/pressure", 0xE01B)
        icon("glyph/pristine", 0xE01C)
        icon("glyph/respiration", 0xE01D)
        icon("glyph/time", 0xE020)
        icon("glyph/sea_creature", 0xE021, 0xE072)
        icon("glyph/speed", 0xE022)
        icon("glyph/sweep", 0xE023)
        icon("glyph/swing_range", 0xE024)
        icon("glyph/treasure", 0xE025)
        icon("glyph/true_defense", 0xE027)
        icon("glyph/trophy", 0xE02A)
        icon("glyph/overbloom", 0xE02B)
        icon("glyph/crit_chance", 0xE02C, 0xE100)
        icon("glyph/farming_fortune", 0xE051)
        icon("glyph/fishing", 0xE052)
        icon("glyph/mining_fortune", 0xE053)
        icon("glyph/foraging_fortune", 0xE054)
        icon("glyph/enchanting", 0xE055)
        icon("glyph/alchemy", 0xE056)
        icon("glyph/carpentry", 0xE057)
        icon("glyph/runecrafting", 0xE058)
        icon("glyph/taming", 0xE059)
        icon("glyph/social", 0xE05A, 0xE07B)
        icon("glyph/hunting", 0xE05B, 0xE087)
        icon("glyph/arrow_left", 0xE060)
        icon("glyph/arrow_right", 0xE061)
        icon("glyph/arrow_up", 0xE062)
        icon("glyph/arrow_down", 0xE063)
        icon("glyph/lock", 0xE066)
        icon("glyph/pin", 0xE067)
        icon("glyph/upgrade", 0xE068)
        icon("glyph/combat", 0x2694)
        icon("glyph/defensive", 0x2624)
        icon("glyph/universal", 0x2742)
        icon("glyph/chisel", 0x2765)
        icon("glyph/shamrock", 0x2618)
        icon("glyph/petals", 0x2724)
        icon("glyph/tracking", 0xE077)
        icon("glyph/charm", 0x2763)
        icon("glyph/wisdom", 0x262F)
    }

    val files get() = icons.values.toSet()
    val codes get() = icons.keys.map { it.code }

    fun file(codepoint: Int) = if (Character.isBmpCodePoint(codepoint)) icons[codepoint.toChar()] else null

    /** True when own SVG icons replace the glyphs of the pack. With [AUTO] the Minecraft font keeps its pixel icons because they fit it. */
    fun smooth(choice: String?, font: String?) = when (choice) {
        "vector" -> true
        "pixel" -> false
        else -> font != "minecraft"
    }

    /** Cuts a text at every known icon. A piece with true is the path of an icon file, one with false is plain text. */
    fun split(text: String): List<Pair<String, Boolean>> {
        val result = ArrayList<Pair<String, Boolean>>()
        var from = 0
        for (i in text.indices) {
            val file = icons[text[i]] ?: continue
            if (i > from) result += text.substring(from, i) to false
            result += file to true
            from = i + 1
        }
        if (from < text.length) result += text.substring(from) to false
        return result
    }

    /** Adds a text with own icons where they are wanted. [color] only matters for a rainbow, any other color comes from the CSS around it. */
    fun NodeBuilder.serverText(text: String, smooth: Boolean, shadow: Boolean, color: String? = null) {
        if (ColorCodes.SIGN in text) return coded(text, color) { piece, tint -> serverText(piece, smooth, shadow, tint) }
        if (!smooth || text.none { it in icons }) return tinted(text, color)
        for ((part, icon) in split(text)) {
            if (icon) img(part, className = "server-icon", style = if (shadow) IconStyle.SHADOW else null) else tinted(part, color)
        }
    }

    fun NodeBuilder.tinted(text: String, color: String?) {
        if (ColorCodes.SIGN in text) coded(text, color) { piece, tint -> tinted(piece, tint) }
        else if (color == null || !Rainbow.isRainbow(color)) +text
        else for ((piece, tint) in Rainbow.pieces(text, color)) span(style = "color: $tint;") { +piece }
    }

    /** Cuts a text at its color codes. A piece with a color of its own is no part of a rainbow. */
    private fun NodeBuilder.coded(text: String, color: String?, draw: NodeBuilder.(String, String?) -> Unit) {
        for (part in TabLine.of(Component.literal(text)).parts) {
            val plain = part.text.filter { it != ColorCodes.SIGN }
            if (plain.isNotEmpty()) span(style = part.css(null)) { draw(plain, color.takeIf { part.color == null }) }
        }
    }
}
