package net.sbo.tapestry.skyblock.statbars.stat

import java.util.regex.Pattern
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout

/**
 * Known action bar parts besides the five stats.
 *
 * @property key The end of the element id, stored in the layout.
 * @property marker A character of every match, a cheap check before [pattern] runs.
 * @property pattern Finds the part. Hypixel sends the Rift clock with the old or the new icon.
 */
internal enum class Extra(val key: String, val title: String, val marker: Char, val pattern: Pattern, val layout: HudLayout) {
    SKILL(
        "skill_xp", "Skill XP", '+',
        Regex("""\+[\d.,]+\h+[A-Za-z][A-Za-z ]*?\h+\((?:[\d.,]+%|[\d.,]+/[\d.,]+[kmbKMB]?)\)""").toPattern(),
        HudLayout(Anchor.BOTTOM, -45f, -124f)
    ),
    RIFT_TIME(
        "rift_time", "Rift Time", 'L',
        Regex("""(?:[\d,]+m\h*)?\d{1,2}s\h*[\x{0444}\x{E020}]\h+Left""").toPattern(),
        HudLayout(Anchor.BOTTOM, -139f, -124f)
    )
}
