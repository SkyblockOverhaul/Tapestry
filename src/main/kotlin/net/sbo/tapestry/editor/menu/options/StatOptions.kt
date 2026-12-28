package net.sbo.tapestry.editor.menu.options

import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.check
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.toggled
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.statbars.stat.Stat
import net.sbo.tapestry.skyblock.statbars.view.StatMode
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

/**
 * Value and the graphic are independent switches, but the last active one stays on. Health offers Hearts as a second graphic, which
 * replaces the bar. Defense is only a number. [stat] is null for an element that is none of the five stats.
 */
internal fun NodeBuilder.formats(screen: HudEditorScreen, target: WeaveUIElement, stat: Stat?) {
    val prefs = screen.settings
    if (SkyBlockHud.reading(target) == null) return
    val key = stat?.name ?: target.id
    val current = if (stat != null) StatMode.of(stat, prefs.statFormats) else StatMode.from(prefs.statFormats[key])
    val switches = stat == null || stat.hasBar
    val value = current.value
    val hearts = current.hearts && stat == Stat.HEALTH
    val bar = current != StatMode.TEXT && !hearts
    val graphic = bar || hearts
    val nameShown = key !in prefs.hiddenStatNames
    fun format(mode: StatMode) {
        screen.showStat(key) { it.copy(statFormats = it.statFormats + (key to mode.name)) }
    }
    div(className = "menu-section") {
        span(className = "menu-label") { +"Show" }
        div(className = "menu-chips") {
            if (switches) chip("Value", value, if (value && !graphic) "Turn on Bar first" else "Numeric value", value && !graphic) {
                format(StatMode.of(!value, bar, hearts))
            }
            if (switches) chip("Bar", bar, if (bar && !value) "Turn on Value first" else "Fill bar", bar && !value) { format(StatMode.of(value, !bar, false)) }
            if (stat == Stat.HEALTH) chip("Hearts", hearts, if (hearts && !value) "Turn on Value first" else "Hearts like vanilla", hearts && !value) {
                format(StatMode.of(value, false, !hearts))
            }
            if (stat != null || graphic) chip("Name", nameShown, "Name under the value") {
                screen.showStat(key) { it.copy(hiddenStatNames = it.hiddenStatNames.toggled(key)) }
            }
        }
    }
    if (stat == Stat.HEALTH) {
        check("Effective Health", prefs.effectiveHealth, "The raw damage you can take, from your health and Defense") {
            screen.configure(screen.settings.copy(effectiveHealth = !screen.settings.effectiveHealth))
        }
    }
    if (stat == Stat.MANA && bar) {
        check("Merge Overflow Mana", prefs.combineMana, "One bar with Overflow Mana on the left") {
            screen.configure(screen.settings.copy(combineMana = !screen.settings.combineMana))
        }
    }
}
