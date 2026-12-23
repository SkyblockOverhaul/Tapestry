package net.sbo.tapestry.editor

import net.sbo.tapestry.api.EditorTarget
import net.sbo.tapestry.api.HudContext
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.SkyBlockHud
import net.sbo.tapestry.skyblock.CustomFrames
import net.sbo.tapestry.skyblock.TabWidgets
import net.sbo.tapestry.skyblock.Looks
import net.sbo.tapestry.skyblock.SkyBlockElement
import net.sbo.tapestry.skyblock.statbars.Stat
import net.sbo.tapestry.skyblock.statbars.StatMode
import net.sbo.tapestry.skyblock.tablist.TabContent
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.vanilla.ActionBarText
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.VanillaLayer
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.span
import kotlin.math.roundToInt

/**
 * Compact menu for one element. A click without dragging or a right click opens it. Every action keeps it open.
 * Only the close button, Escape, a click outside or switching to vanilla closes it.
 * The tool row stays below the header on every tab. Elements with style parts show one tab per part.
 * The Frame tab starts with the element options. The scoreboard Sections tab orders, hides and colors its sections.
 */
internal fun NodeBuilder.elementOptions(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    val menu = panel.menu
    val open: (EditorTarget?) -> Unit = { panel.options(it) }
    val board = target === SkyBlockHud.board
    val stat = SkyBlockHud.statFor(target)
    val parts = target.styleParts
    val chosen = (parts.firstOrNull { it.key == menu.part } ?: parts.firstOrNull())?.let {
        if (it === TabList.people) TabList.widgetPart(TabContent.PLAYERS, emptyMap()) else it
    }
    val size = if (chosen != null) " customize-options" else if (board) " board-options" else ""
    div(id = "element-options", className = "options-window$size", style = menu.style, key = target.editorId, ref = menu.node) {
        div(className = "menu-header") {
            div(id = "options-grip", className = "menu-title", title = "Drag to move") { +target.label }
            if (stat != null && !menu.copying) {
                fun step(direction: Int) {
                    val count = Stat.entries.size
                    var index = (stat.ordinal + count + direction) % count
                    if (SkyBlockHud.stats[index] === SkyBlockHud.mergedOverflow) index = (index + count + direction) % count
                    open(SkyBlockHud.stats[index])
                }
                button(className = "menu-icon", title = "Previous stat", onClick = { step(-1) }) { +"<" }
                button(className = "menu-icon", title = "Next stat", onClick = { step(1) }) { +">" }
            }
            if (chosen != null && !menu.copying) {
                val simple = screen.settings.simple
                button(className = "menu-simple" + if (simple) " on" else "",
                    title = if (simple) "Show every setting" else "Show only the most important settings",
                    onClick = { screen.configure(screen.settings.copy(simple = !screen.settings.simple)) }) { +"Simple" }
            }
            button(className = "menu-icon", title = "Close (Esc)", onClick = {
                if (menu.copying) {
                    menu.copying(screen, false)
                    panel.changed()
                } else open(null)
            }) { +"x" }
        }
        if (menu.copying) {
            copyStyle(screen, target, panel)
            return@div
        }
        tools(screen, target, panel)
        if (chosen == null) {
            placement(screen, target)
            footer(screen, target, open)
            return@div
        }
        tabs(screen, target, panel, chosen.key)
        when (chosen.key) {
            Looks.SECTIONS -> if (target === VanillaHud.playerList) tabWidgets(screen, target, panel) else sections(screen, target, panel)
            Looks.FRAME -> {
                val shows = target is SkyBlockElement && !board && SkyBlockHud.reading(target) != null
                if (shows || placed(screen, target)) div(className = "menu-options") {
                    placement(screen, target)
                    if (shows) formats(screen, target, stat)
                }
                customize(screen, target, chosen) {
                    if (CustomFrames.isFrame(target)) deleteFrame(screen, target as SkyBlockElement, open)
                    else if (TabWidgets.section(target) != null) {
                        button(className = "menu-link menu-end", onClick = {
                            val key = TabWidgets.section(target)?.name ?: return@button
                            open(null)
                            SkyBlockHud.save()
                            screen.configure(screen.settings.copy(tabWidgets = screen.settings.tabWidgets - key))
                        }) { +"Remove widget" }
                    } else if (target === SkyBlockHud.inventory || target === SkyBlockHud.armor || target === SkyBlockHud.equipment) {
                        button(className = "menu-link menu-end", onClick = {
                            val prefs = screen.settings
                            open(null)
                            SkyBlockHud.save()
                            screen.configure(when (target) {
                                SkyBlockHud.inventory -> prefs.copy(inventoryHud = false)
                                SkyBlockHud.armor -> prefs.copy(armorHud = false)
                                else -> prefs.copy(equipmentHud = false)
                            })
                        }) { +"Disable HUD" }
                    } else if (target is VanillaLayer && target.replacement != null) {
                        val custom = target.replacement!!
                        if (target === VanillaHud.actionBar) statBarLink(screen, open)
                        button(className = "menu-link menu-end", onClick = {
                            screen.configure(custom.toggle(screen.settings, false))
                            open(target)
                        }) { +(if (target === VanillaHud.actionBar) "Use vanilla text" else "Use vanilla " + target.label.lowercase()) }
                    } else switchBack(screen, target, board, open)
                }
            }
            else -> {
                val custom = (target as? VanillaLayer)?.replacement
                if (custom != null && placed(screen, target)) div(className = "menu-options") { placement(screen, target) }
                customize(screen, target, chosen) {
                    if (custom != null) button(className = "menu-link menu-end", onClick = {
                        screen.configure(custom.toggle(screen.settings, false))
                        open(target)
                    }) { +("Use vanilla " + target.label.lowercase()) }
                }
            }
        }
    }
}

/**
 * The small bar shown while picking. The element itself is clicked on the HUD.
 * Copy from takes the look of one element and returns to the settings. Apply to writes this look onto every clicked one.
 */
private fun NodeBuilder.copyStyle(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    val menu = panel.menu
    fun change(action: () -> Unit) {
        action()
        panel.changed()
    }
    div(className = "menu-chips style-parts") {
        button(className = "menu-chip" + if (!menu.copyTo) " on" else "", title = "${target.label} takes the look of another element",
            onClick = { change { menu.copyTo = false } }) { +"Copy from" }
        button(className = "menu-chip" + if (menu.copyTo) " on" else "", title = "Other elements take the look of ${target.label}",
            onClick = { change { menu.copyTo = true } }) { +"Apply to" }
    }
    span(className = "copy-hint") {
        +if (menu.copyTo) "Click every element on the HUD that should look like ${target.label}."
        else "Click an element on the HUD. ${target.label} takes its look."
    }
    button(className = "menu-check copy-colors" + if (menu.copyColors) " on" else "", title = "Off keeps for example Health red and Mana blue",
        onClick = { change { menu.copyColors = !menu.copyColors } }) {
        span(className = "menu-box") { if (menu.copyColors) +"x" }
        span { +"Also copy text and bar colors" }
    }
    div(className = "menu-footer") {
        button(className = "menu-link", title = "Back to the settings (Esc)", onClick = { change { menu.copying(screen, false) } }) {
            +if (menu.copied.isEmpty()) "Cancel" else "Done"
        }
    }
}

private fun NodeBuilder.tools(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    val disabled = target.locked || target.hidden
    div(className = "menu-row") {
        val eye = if (target.hidden) "Show" else "Hide"
        tool(if (target.hidden) "eye-off" else "eye", eye, target.hidden) { screen.hide(target) }
        val lock = if (target.locked) "Unlock" else "Lock"
        tool(if (target.locked) "lock" else "unlock", lock, target.locked) { screen.lock(target) }
        val game = screen.settings.context == HudContext.GAME
        tool("reset", if (game) "Reset position and scale" else "Back to the Game position", false) { screen.reset(target) }
        if (screen.grouped(target)) {
            button(className = "menu-chip", title = "Leave the group", onClick = { screen.detach(target) }) { +"Detach" }
        }
        if (target.styleParts.isNotEmpty()) {
            button(className = "menu-chip menu-copy", title = "Copy the look from or to another element", onClick = {
                screen.finishStyle()
                panel.menu.copying(screen, true)
                panel.changed()
            }) { +"Copy style" }
        }
        div(className = "menu-stepper") {
            button(className = "menu-icon", title = "Smaller", disabled = disabled || target.scale <= 0.5f,
                onClick = { screen.adjustScale(target, -0.1f) }) { +"-" }
            span(className = "menu-scale") { +((target.scale * 100).roundToInt().toString() + "%") }
            button(className = "menu-icon", title = "Larger", disabled = disabled || target.scale >= 5f,
                onClick = { screen.adjustScale(target, 0.1f) }) { +"+" }
        }
    }
}

/**
 * Shows whether the element has its own placement in this context.
 * Use everywhere copies the current placement to Game, Chat and Inventory.
 */
private fun NodeBuilder.placement(screen: HudEditorScreen, target: EditorTarget) {
    if (!placed(screen, target)) return
    val mode = screen.settings.context
    val name = mode.name.lowercase().replaceFirstChar(Char::uppercaseChar)
    div(className = "menu-section") {
        span(className = "menu-hint") {
            +when {
                screen.ownIn(target, mode) -> "Own position in $name"
                mode == HudContext.GAME -> "Chat or Inventory differ"
                else -> "Follows the Game position"
            }
        }
        button(className = "menu-chip", title = "Use this position and scale in Game, Chat and Inventory",
            onClick = { screen.useEverywhere(target) }) { +"Use everywhere" }
    }
}

/** The placement line shows outside Game or when another context differs. */
private fun placed(screen: HudEditorScreen, target: EditorTarget) =
    screen.settings.context != HudContext.GAME || target.snapshot().overrides.isNotEmpty()

private fun NodeBuilder.tool(icon: String, hint: String, marked: Boolean, action: () -> Unit) {
    button(className = "menu-icon" + if (marked) " marked" else "", title = hint, onClick = { action() }) {
        img("tapestry:icons/$icon.svg", className = "glyph", alt = hint)
    }
}

/**
 * Value and the graphic are independent switches. The last active one stays on.
 * Health offers Hearts as a second graphic. Bar and Hearts replace each other.
 */
private fun NodeBuilder.formats(screen: HudEditorScreen, target: SkyBlockElement, stat: Stat?) {
    val prefs = screen.settings
    SkyBlockHud.reading(target) ?: return
    val key = stat?.name ?: target.id
    val current = StatMode.from(prefs.statFormats[key])
    val value = current.value
    val hearts = current.hearts && stat == Stat.HEALTH
    val bar = current != StatMode.TEXT && !hearts
    val graphic = bar || hearts
    val nameShown = key !in prefs.hiddenStatNames
    fun format(mode: StatMode) {
        val settings = screen.settings
        screen.configure(settings.copy(statFormats = settings.statFormats + (key to mode.name)))
    }
    div(className = "menu-section") {
        span(className = "menu-label") { +"Show" }
        div(className = "menu-chips") {
            button(className = "menu-chip" + if (value) " on" else "", disabled = value && !graphic,
                title = if (value && !graphic) "Turn on Bar first" else "Numeric value",
                onClick = { format(StatMode.of(!value, bar, hearts)) }) { +"Value" }
            button(className = "menu-chip" + if (bar) " on" else "", disabled = bar && !value,
                title = if (bar && !value) "Turn on Value first" else "Fill bar",
                onClick = { format(StatMode.of(value, !bar, false)) }) { +"Bar" }
            if (stat == Stat.HEALTH) {
                button(className = "menu-chip" + if (hearts) " on" else "", disabled = hearts && !value,
                    title = if (hearts && !value) "Turn on Value first" else "Hearts like vanilla",
                    onClick = { format(StatMode.of(value, false, !hearts)) }) { +"Hearts" }
            }
            if (stat != null || graphic) {
                button(className = "menu-chip" + if (nameShown) " on" else "", title = "Name under the value", onClick = {
                    val settings = screen.settings
                    val names = settings.hiddenStatNames
                    screen.configure(settings.copy(hiddenStatNames = if (key in names) names - key else names + key))
                }) { +"Name" }
            }
        }
    }
    if (stat == Stat.MANA && bar) {
        val merged = prefs.combineMana
        button(className = "menu-check" + if (merged) " on" else "", title = "One bar with Overflow Mana on the left",
            onClick = { screen.configure(screen.settings.copy(combineMana = !screen.settings.combineMana)) }) {
            span(className = "menu-box") { if (merged) +"x" }
            span { +"Merge Overflow Mana" }
        }
    }
}

/** Vanilla layers that have a SkyBlock replacement offer it here. */
private fun NodeBuilder.footer(screen: HudEditorScreen, target: EditorTarget, open: (EditorTarget?) -> Unit) {
    val prefs = screen.settings
    when {
        target === VanillaHud.scoreboard -> div(className = "menu-footer") {
            button(className = "menu-action", onClick = {
                screen.configure(screen.settings.copy(customScoreboard = true))
                open(SkyBlockHud.board)
            }) { +"Use custom scoreboard" }
        }
        target === VanillaHud.actionBar -> div(className = "menu-footer") {
            button(className = "menu-action", onClick = {
                screen.configure(ActionBarText.toggle(screen.settings, true))
                open(target)
            }) { +"Customize text" }
            statBarLink(screen, open)
            if (prefs.statBars) switchBack(screen, target, false, open)
        }
        target is VanillaLayer && target.replacement != null -> div(className = "menu-footer") {
            val custom = target.replacement!!
            button(className = "menu-action", onClick = {
                screen.configure(custom.toggle(screen.settings, true))
                open(target)
            }) { +("Use custom " + target.label.lowercase()) }
        }
    }
}

/** The stats of the action bar are own elements. The link turns them on or leads to them. */
private fun NodeBuilder.statBarLink(screen: HudEditorScreen, open: (EditorTarget?) -> Unit) {
    button(className = "menu-link", title = "Health, Defense, Mana and more as own elements", onClick = {
        if (!screen.settings.statBars) screen.configure(screen.settings.copy(statBars = true))
        open(SkyBlockHud.stats.firstOrNull())
    }) { +if (screen.settings.statBars) "Edit stats" else "Use stat bars" }
}

/** Turns the SkyBlock replacement off. The menu switches to the vanilla element like the way back does. */
private fun NodeBuilder.switchBack(screen: HudEditorScreen, target: EditorTarget, board: Boolean, open: (EditorTarget?) -> Unit) {
    if (target !is SkyBlockElement && target !== VanillaHud.actionBar) return
    button(className = "menu-link menu-end", onClick = {
        val settings = screen.settings
        screen.configure(if (board) settings.copy(customScoreboard = false) else settings.copy(statBars = false))
        open(if (board) VanillaHud.scoreboard else VanillaHud.actionBar)
    }) { +if (board) "Use vanilla scoreboard" else "Use vanilla action bar" }
}

/** Removes a free frame. The first click arms the button, the second deletes the frame with its style. */
private fun NodeBuilder.deleteFrame(screen: HudEditorScreen, target: SkyBlockElement, open: (EditorTarget?) -> Unit) {
    val armed = screen.menu.deleting == target.id
    button(className = "menu-link menu-end" + if (armed) " danger" else "", onClick = {
        if (!armed) {
            screen.menu.deleting = target.id
            screen.refreshMenu()
        } else {
            screen.menu.deleting = null
            val settings = screen.settings
            open(null)
            screen.configure(settings.copy(
                frames = settings.frames - target.id,
                styles = settings.styles - target.id,
                groups = settings.groups.mapValues { (_, groups) -> groups.detach(target.id) }
            ))
        }
    }) { +if (armed) "Click again to delete" else "Delete frame" }
}
