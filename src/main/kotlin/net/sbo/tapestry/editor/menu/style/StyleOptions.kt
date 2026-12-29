package net.sbo.tapestry.editor.menu.style

import kotlin.math.ceil
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StyleKind
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.menu.SimpleMode
import net.sbo.tapestry.editor.menu.options.areaHeight
import net.sbo.tapestry.editor.menu.options.formats
import net.sbo.tapestry.editor.menu.placed
import net.sbo.tapestry.editor.menuIcon
import net.sbo.tapestry.element.WeaveUIElement
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.statbars.stat.Stat
import net.sbo.tapestry.skyblock.statbars.view.StatMode
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.chat.ChatLook
import net.sbo.tapestry.vanilla.experience.ExperienceBar
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.span

private const val PARTS_PER_ROW = 7

internal fun NodeBuilder.tabs(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel, current: String) {
    if (target.styleParts.size < 2) return
    val style = screen.settings.styles[target.editorId].orEmpty()
    fun open(key: String) {
        screen.finishStyle()
        panel.menu.choose(screen, key)
        panel.changed()
    }
    div(className = "menu-chips style-parts" + if (target.styleParts.size > PARTS_PER_ROW) " wrapped" else "") {
        for (part in target.styleParts) {
            val edited = if (part.key == Looks.SECTIONS) style.keys.any { key -> target.styleParts.none { it.key == key } && StyleChanges.changed(target, key, style) }
            else StyleChanges.changed(target, part, style)
            chip(part.title, part.key == current, StyleHints.tab(part.key), style = if (edited) "edited" else "") { open(part.key) }
        }
    }
}

/**
 * The style tab of one part with one row per property. A row whose condition is not met stays in place but is disabled, so rows never
 * jump. Simple mode leaves such rows out together with the fine tuning, see [SimpleMode].
 *
 * A linked bar follows the frame width and its slider only shows that width. Unlinking stores the current width.
 */
internal fun NodeBuilder.customize(screen: HudEditorScreen, target: EditorTarget, chosen: StylePart, actions: NodeBuilder.() -> Unit = {}) {
    val style = screen.settings.styles[target.editorId].orEmpty()
    val values = style[chosen.key].orEmpty()
    fun current(key: String) = values[key]
        ?: chosen.defaults.entries.firstOrNull { it.key.key == key }?.let { StyleChanges.base(target, chosen, it.key, style) ?: it.value }
    val note = (if (placed(screen, target)) 24 else 0) + areaHeight(target)
    val limitHeight = when {
        target !== SkyBlockHud.board && !(target === VanillaHud.playerList && screen.menu.part == Looks.SECTIONS) -> {
            val rows = when {
                target === VanillaHud.actionBar -> 204
                chosen.key == Looks.FRAME && SkyBlockHud.reading(target) != null -> if (mergeRow(screen, target)) 165 else 146
                target.styleParts.size > PARTS_PER_ROW -> 134
                else -> 118
            }
            "max-height: min(62vh, ${screen.menu.room(screen, rows + note)}px);"
        }
        chosen.key == Looks.FRAME || chosen.key == Looks.DISPLAY -> "max-height: ${screen.menu.room(screen, 118 + note)}px;"
        else -> "max-height: ${screen.menu.room(screen, 260 + contentHeight(chosen)).coerceAtMost(132)}px;"
    }
    div(className = "style-list", style = limitHeight) {
        fun on(prop: StyleProp): Boolean {
            val needed = prop.requires
            val own = when {
                prop == StyleProp.SMOOTH -> chosen.props.any { it.kind == StyleKind.IMAGE && !current(it.key).isNullOrEmpty() && on(it) }
                needed == null -> true
                prop.requiresValue != null -> current(needed) in prop.requiresValue.split('|') &&
                    (needed != StyleProp.IMAGE_MODE.key || imageSet(chosen, ::current))
                chosen.props.any { it.key == needed && it.kind == StyleKind.IMAGE } -> !current(needed).isNullOrEmpty()
                else -> current(needed)?.toIntOrNull() ?: 0 > 0
            }
            val parent = chosen.props.firstOrNull { it.key == needed }
            return own && (parent == null || on(parent))
        }
        val simple = screen.settings.simple
        var tucked = 0
        for (prop in chosen.props) {
            if (prop == StyleProp.CHAT_WIDTH) continue
            val stored = values[prop.key]
            val enabled = on(prop)
            if (!enabled && (simple || prop.hideOff)) continue
            if (prop == StyleProp.BORDER_COLOR && current(StyleProp.BORDER_SIDES.key) == StyleProp.CORNERS) continue
            if (simple && SimpleMode.hides(prop)) {
                if (StyleChanges.changed(target, chosen, prop, style)) tucked++
                continue
            }
            val title = chosen.title(prop)
            val linkable = StyleChanges.follows(chosen, prop)
            val base = StyleChanges.base(target, chosen, prop, style)
            val shown = stored ?: base ?: ((target as? WeaveUIElement)?.look?.track
                    ?: if (target === VanillaHud.experienceBar) ExperienceBar.trackWidth else Looks.TRACK_WIDTH).toString()
            row(chosen.key + "/" + prop.key, title, StyleHints.row(chosen, prop), StyleChanges.changed(target, chosen, prop, style), enabled, { screen.restyle(target, chosen.key, prop, null, true) }) {
                if (linkable) link(screen, target, prop, stored == null, shown)
                val limit = when {
                    prop == StyleProp.RADIUS && StyleProp.HEIGHT in chosen.props -> ((current(StyleProp.HEIGHT.key)?.toIntOrNull() ?: 0) / 2).coerceIn(1, prop.max)
                    prop == StyleProp.SIZE && target === VanillaHud.chat -> ChatLook.MAX_SIZE
                    prop == StyleProp.BOX_WIDTH -> ceil(screen.width / target.scale).toInt().coerceAtMost(prop.max)
                    prop == StyleProp.BOX_HEIGHT -> ceil(screen.height / target.scale).toInt().coerceAtMost(prop.max)
                    else -> prop.max
                }
                styleControl(screen, target, chosen.key, prop, shown, base, enabled && !(linkable && stored == null), limit)
            }
            if (prop.kind == StyleKind.IMAGE && screen.menu.picker == chosen.key + "/" + prop.key) picker(screen, target, chosen.key, prop, stored)
        }
        if (tucked > 0) button(className = "menu-link", title = "Simple mode hides them, they still apply",
            onClick = { screen.configure(screen.settings.copy(simple = false)) }) { +"$tucked more changed. Show all settings" }
    }
    div(className = "menu-footer") {
        button(className = "menu-link", title = "Sets only this tab back to the default look", disabled = !StyleChanges.changed(target, chosen, style),
            onClick = { screen.restyle(target, chosen.key, null, null, true) }) { +("Reset " + chosen.title) }
        button(className = "menu-link", title = "Sets every tab back to the default look. The place stays", disabled = style.keys.none { StyleChanges.changed(target, it, style) },
            onClick = { screen.restyle(target, "", null, null, true) }) { +"Reset all" }
        actions()
    }
}

private fun NodeBuilder.row(key: String, title: String, hint: String, set: Boolean, enabled: Boolean, reset: () -> Unit, control: NodeBuilder.() -> Unit) {
    div(className = "style-row" + if (enabled) "" else " off", key = key) {
        span(className = "style-label" + if (set) " set" else "", title = hint) { +title }
        div(className = "style-control") { control() }
        menuIcon("reset", "Reset $title", "style-reset", !set, reset)
    }
}

/** The room of the extra lists above the style of some sections of the scoreboard. */
private fun contentHeight(chosen: StylePart) = when (chosen.key) {
    Section.EVENT.part -> 70
    Section.STATS.part, Section.WIDGETS.part -> 40
    else -> 0
}

/** Mana with a bar has one more row above the list, see [formats]. */
private fun mergeRow(screen: HudEditorScreen, target: EditorTarget) =
    SkyBlockHud.statFor(target) == Stat.MANA && StatMode.of(Stat.MANA, screen.settings.statFormats) != StatMode.TEXT

private fun imageSet(part: StylePart, current: (String) -> String?) =
    StyleProp.IMAGE !in part.props || !current(StyleProp.IMAGE.key).isNullOrEmpty()

private fun NodeBuilder.link(screen: HudEditorScreen, target: EditorTarget, prop: StyleProp, linked: Boolean, width: String) {
    val title = if (linked) "Follows the frame width. Click to set it separately" else "Separate width. Click to follow the frame"
    menuIcon(if (linked) "link" else "unlink", title, if (linked) "style-link marked" else "style-link") {
        screen.restyle(target, Looks.BAR, prop, if (linked) width else null, true)
    }
}
