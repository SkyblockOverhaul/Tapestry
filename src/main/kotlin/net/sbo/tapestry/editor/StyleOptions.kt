package net.sbo.tapestry.editor

import net.sbo.tapestry.api.EditorTarget
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.SkyBlockHud
import net.sbo.tapestry.api.StyleKind
import net.sbo.tapestry.api.StylePart
import net.sbo.tapestry.api.StyleProp
import net.sbo.tapestry.skyblock.Looks
import net.sbo.tapestry.skyblock.SkyBlockElement
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.tablist.TabList
import net.sbo.tapestry.textures.FontLibrary
import net.sbo.tapestry.textures.TextureLibrary
import net.sbo.tapestry.vanilla.ExperienceBar
import net.sbo.tapestry.vanilla.ExperienceStyle
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.chat.ChatLook
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.colorInput
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.input
import net.sbo.weaveui.core.dsl.numberInput
import net.sbo.weaveui.core.dsl.scroll
import net.sbo.weaveui.core.dsl.select
import net.sbo.weaveui.core.dsl.slider
import net.sbo.weaveui.core.dsl.span
import java.util.Locale
import kotlin.math.roundToInt

/** One tab per part. An underline marks a part with changes. A single part needs no tabs. */
internal fun NodeBuilder.tabs(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel, current: String) {
    if (target.styleParts.size < 2) return
    val style = screen.settings.styles[target.editorId].orEmpty()
    fun open(key: String) {
        screen.finishStyle()
        panel.menu.choose(screen, key)
        panel.changed()
    }
    div(className = "menu-chips style-parts") {
        for (part in target.styleParts) {
            val edited = if (part.key == Looks.SECTIONS) style.keys.any { it == Looks.ROWS || it.startsWith("section.") || TabList.isWidget(it) }
            else !style[part.key].isNullOrEmpty()
            val state = (if (part.key == current) " on" else "") + if (edited) " edited" else ""
            button(className = "menu-chip$state", onClick = { open(part.key) }) { +part.title }
        }
    }
}

/**
 * Style tab for one part. One row per property.
 * Sliders and colors preview live. Releasing a slider or choosing another control saves once.
 * A label in accent color marks a changed property. Its reset button restores the default.
 * A row whose condition is not met stays in place but is disabled, so rows never jump.
 * The bar width row has a link button. A linked bar follows the frame width and its slider only shows that width.
 * Unlinking stores the current width. Linking again removes it.
 * Simple mode leaves out fine tuning and disabled rows. A link tells how many hidden rows are changed, see [SimpleMode].
 * [actions] adds links to the end of the footer.
 */
internal fun NodeBuilder.customize(screen: HudEditorScreen, target: EditorTarget, chosen: StylePart, actions: NodeBuilder.() -> Unit = {}) {
    val style = screen.settings.styles[target.editorId].orEmpty()
    val values = style[chosen.key].orEmpty()
    fun current(key: String) = values[key] ?: chosen.defaults.entries.firstOrNull { it.key.key == key }?.value
    val limitHeight = when {
        target !== SkyBlockHud.board && !(target === VanillaHud.playerList && screen.menu.part == Looks.SECTIONS) -> {
            val rows = if (chosen.key == Looks.FRAME && SkyBlockHud.reading(target) != null) 146 else 118
            "max-height: min(62vh, ${(screen.height - rows).coerceAtLeast(36)}px);"
        }
        chosen.key == Looks.FRAME -> "max-height: ${(screen.height - 118).coerceAtLeast(36)}px;"
        chosen.key == Looks.DISPLAY -> ""
        else -> "max-height: ${(screen.height - 202).coerceIn(36, 132)}px;"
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
        for ((prop, fallback) in chosen.defaults) {
            val stored = values[prop.key]
            val enabled = on(prop)
            if (!enabled && (simple || prop.hideOff)) continue
            if (simple && SimpleMode.hides(prop)) {
                if (stored != null) tucked++
                continue
            }
            val title = chosen.title(prop)
            val linkable = prop == StyleProp.WIDTH && chosen.key == Looks.BAR
            val shown = stored ?: when {
                linkable -> ((target as? SkyBlockElement)?.look?.track
                    ?: if (target === VanillaHud.experienceBar) ExperienceBar.trackWidth else Looks.TRACK_WIDTH).toString()
                prop == StyleProp.FILL_END -> fadeEnd(target, current(StyleProp.FILL.key))
                prop == StyleProp.EDGE -> current(StyleProp.SLICE.key) ?: StyleProp.DEFAULT_SLICE.toString()
                else -> fallback
            }
            row(chosen.key + "/" + prop.key, title, stored != null, enabled, { screen.restyle(target, chosen.key, prop, null, true) }) {
                if (linkable) link(screen, target, prop, stored == null, shown)
                val limit = if (prop == StyleProp.RADIUS && StyleProp.HEIGHT in chosen.props) {
                    ((current(StyleProp.HEIGHT.key)?.toIntOrNull() ?: 0) / 2).coerceIn(1, prop.max)
                } else if (prop == StyleProp.SIZE && target === VanillaHud.chat) ChatLook.MAX_SIZE else prop.max
                control(screen, target, chosen.key, prop, shown, enabled && !(linkable && stored == null), limit)
            }
            if (prop.kind == StyleKind.IMAGE && screen.menu.picker == chosen.key + "/" + prop.key) picker(screen, target, chosen.key, prop, stored)
        }
        if (tucked > 0) button(className = "menu-link", title = "Simple mode hides them, they still apply",
            onClick = { screen.configure(screen.settings.copy(simple = false)) }) { +"$tucked more changed. Show all settings" }
    }
    div(className = "menu-footer") {
        button(className = "menu-link", disabled = values.isEmpty(),
            onClick = { screen.restyle(target, chosen.key, null, null, true) }) { +("Reset " + chosen.title) }
        button(className = "menu-link", disabled = style.isEmpty(),
            onClick = { screen.restyle(target, "", null, null, true) }) { +"Reset all" }
        actions()
    }
}

private fun NodeBuilder.row(key: String, title: String, set: Boolean, enabled: Boolean, reset: () -> Unit, control: NodeBuilder.() -> Unit) {
    div(className = "style-row" + if (enabled) "" else " off", key = key) {
        span(className = "style-label" + if (set) " set" else "") { +title }
        div(className = "style-control") { control() }
        button(className = "menu-icon style-reset", title = "Reset $title", disabled = !set, onClick = { reset() }) {
            img("tapestry:icons/reset.svg", className = "glyph", alt = "Reset")
        }
    }
}

/** True while the part has no frame image or has one set. Rows of the image placement need the image. */
private fun imageSet(part: StylePart, current: (String) -> String?) =
    StyleProp.IMAGE !in part.props || !current(StyleProp.IMAGE.key).isNullOrEmpty()

/**
 * The image list of one image row. A click on a tile sets the file, None clears it.
 * Hovering a tile shows a delete button. The first click arms it, the second removes the file from the folder.
 * A row that showed the removed file falls back to None.
 * Import opens the system file dialog. Open folder shows `config/tapestry/textures`. Files dropped onto the editor land here too.
 * Big files are marked, they cost a lot of texture memory.
 */
private fun NodeBuilder.picker(screen: HudEditorScreen, target: EditorTarget, part: String, prop: StyleProp, current: String?) {
    val menu = screen.menu
    div(className = "image-picker", key = part + "/" + prop.key + "/picker") {
        div(className = "image-grid") {
            button(className = "image-tile none" + if (current == null) " on" else "", title = "No image",
                onClick = { screen.restyle(target, part, prop, null, true) }) { +"None" }
            for (file in TextureLibrary.files) {
                val state = (if (file.name == current) " on" else "") + if (file.large) " large" else ""
                val title = file.name + " (" + kilobytes(file.bytes) + ")" + if (file.large) ". Large file, uses a lot of memory" else ""
                val armed = menu.deleting == file.name
                div(className = "image-cell" + if (armed) " armed" else "", key = file.name) {
                    button(className = "image-tile$state", title = title, onClick = {
                        menu.deleting = null
                        screen.restyle(target, part, prop, file.name, true)
                    }) {
                        img(TextureLibrary.src(file.name), className = "image-thumb", alt = file.name)
                    }
                    button(className = "image-delete", title = if (armed) "Click again to delete ${file.name}" else "Delete ${file.name}", onClick = {
                        if (!armed) {
                            menu.deleting = file.name
                            screen.refreshMenu()
                        } else {
                            menu.deleting = null
                            TextureLibrary.delete(file.name) { removed ->
                                if (!removed) menu.notice = "Could not delete ${file.name}."
                                else if (current == file.name) screen.restyle(target, part, prop, null, true)
                                screen.refreshMenu()
                            }
                        }
                    }) { +if (armed) "?" else "x" }
                }
            }
        }
        if (TextureLibrary.files.isEmpty()) div(className = "image-hint") { +"Drop images onto the editor or import them. PNG, APNG, GIF, JPEG, BMP, TGA and SVG." }
        if (current != null && !TextureLibrary.exists(current)) div(className = "image-hint warn") { +"$current is missing from the texture folder." }
        menu.notice?.let { div(className = "image-hint warn") { +it } }
        div(className = "menu-footer") {
            button(className = "menu-link", onClick = { TextureLibrary.pick { added, refused -> screen.imported(added, refused) } }) { +"Import..." }
            button(className = "menu-link", onClick = { TextureLibrary.openFolder() }) { +"Open folder" }
        }
    }
}

private fun kilobytes(bytes: Long) = if (bytes >= 1024 * 1024) "%.1f MB".format(Locale.ROOT, bytes / 1024f / 1024f) else "${(bytes + 1023) / 1024} KB"

/** Toggles whether the bar width follows the frame width. */
private fun NodeBuilder.link(screen: HudEditorScreen, target: EditorTarget, prop: StyleProp, linked: Boolean, width: String) {
    val title = if (linked) "Follows the frame width. Click to set it separately" else "Separate width. Click to follow the frame"
    button(className = "menu-icon style-link" + if (linked) " marked" else "", title = title,
        onClick = { screen.restyle(target, Looks.BAR, prop, if (linked) width else null, true) }) {
        img(if (linked) "tapestry:icons/link.svg" else "tapestry:icons/unlink.svg", className = "glyph", alt = "Link")
    }
}

/** The end color a gradient uses while none is stored. */
private fun fadeEnd(target: EditorTarget, fill: String?): String {
    val base = fill?.let { StyleProp.argb(it) } ?: automatic(target)
    return StyleProp.color(Looks.shade(base))
}

/**
 * The scoreboard sections in one list. Drag a row to reorder it. The swatch sets its color and the eye hides it.
 * Clicking a row selects it. Its font, color, size, shadow and alignment show below the list.
 * Purse and Bits also show the coin gains switch, because it only changes those two lines.
 * All sections styles every line at once. A section value wins over it.
 */
internal fun NodeBuilder.sections(screen: HudEditorScreen, target: EditorTarget, panel: EditorPanel) {
    val prefs = screen.settings
    val style = prefs.styles[target.editorId].orEmpty()
    val hidden = prefs.hiddenSections
    val dragged = panel.menu.draggedSection
    val selected = Section.entries.firstOrNull { it.name == panel.menu.section }
    div(className = "section-all" + (if (selected == null) " picked" else "") + if (style[Looks.ROWS].isNullOrEmpty()) "" else " set",
        title = "Style every line at once") {
        span(className = "section-handle") { +"*" }
        span(className = "section-name") { +"All sections" }
    }
    scroll(className = "menu-list weaveui-autohide") {
        for (section in Section.ordered(prefs.scoreOrder)) {
            val key = section.name
            val shown = if (section.tab) key in prefs.tabSections else key !in hidden
            val own = style[section.part]
            val state = (if (shown) " shown" else " concealed") + (if (key == dragged) " dragging" else "") + if (section == selected) " picked" else ""
            div(className = "section-row$state", id = "section-$key", key = key, title = "Drag to reorder. Click to style") {
                span(className = "section-handle") { +"::" }
                span(className = "section-name" + if (own.isNullOrEmpty()) "" else " set") { +section.title }
                val color = own?.get(StyleProp.COLOR.key) ?: style[Looks.ROWS]?.get(StyleProp.COLOR.key) ?: section.color
                colorInput(value = StyleProp.argb(color) ?: -1, alpha = true, className = "style-color section-color",
                    onChange = { screen.restyle(target, section.part, StyleProp.COLOR, StyleProp.color(it), false) })
                val hint = (if (shown) "Hide " else "Show ") + section.title
                button(className = "section-eye" + if (shown) " on" else "", title = hint, onClick = {
                    val settings = screen.settings
                    val current = if (section.tab) settings.tabSections else settings.hiddenSections
                    val next = if (key in current) current - key else current + key
                    screen.configure(if (section.tab) settings.copy(tabSections = next) else settings.copy(hiddenSections = next))
                }) {
                    img("tapestry:icons/" + (if (shown) "eye" else "eye-off") + ".svg", className = "glyph", alt = hint)
                }
            }
        }
    }
    div(className = "section-style") {
        if (selected == Section.PURSE || selected == Section.BITS) {
            val gains = prefs.showCoinGains
            button(className = "menu-check" + if (gains) " on" else "", title = "The (+20) after Purse and Bits",
                onClick = { screen.configure(screen.settings.copy(showCoinGains = !screen.settings.showCoinGains)) }) {
                span(className = "menu-box") { if (gains) +"x" }
                span { +"Show coin gains (+20)" }
            }
        }
        customize(screen, target, Looks.sectionPart(selected, style[Looks.ROWS].orEmpty()))
    }
}

private fun NodeBuilder.control(
    screen: HudEditorScreen,
    target: EditorTarget,
    part: String,
    prop: StyleProp,
    value: String,
    enabled: Boolean,
    limit: Int
) {
    fun set(text: String, commit: Boolean) {
        screen.restyle(target, part, prop, text, commit)
        if (prop == StyleProp.LABEL) showName(screen, target)
    }
    when (prop.kind) {
        StyleKind.TEXT -> {
            val customLines = part == Section.CUSTOM.part && prop == StyleProp.CUSTOM_TEXT
            val hint = when {
                prop == StyleProp.PREFIX -> "Default label"
                customLines -> "Line 1 | Line 2"
                else -> "Server text"
            }
            val limitChars = when {
                prop == StyleProp.PREFIX -> 40
                customLines -> 240
                else -> 80
            }
            input(className = "search section-text", placeholder = hint, value = value,
                onInput = { screen.restyle(target, part, prop, it.value.take(limitChars).ifEmpty { null }, false) })
        }
        StyleKind.LENGTH -> {
            val drawn = if (prop == StyleProp.FRAME_HEIGHT) target.drawnHeight else target.drawnWidth
            val current = value.toIntOrNull() ?: (drawn / target.scale).roundToInt()
            val shown = current.coerceIn(prop.min, limit)
            slider(value = shown, min = prop.min, max = limit, className = "style-slider", disabled = !enabled,
                onChange = { set(it.toString(), false) }, onChangeEnd = { set(it.toString(), true) })
            numberInput(value = shown, min = prop.min, max = limit, className = "style-number", disabled = !enabled,
                onChange = { set(it.toString(), true) })
        }
        StyleKind.COLOR -> {
            val argb = StyleProp.argb(value) ?: automatic(target)
            colorInput(value = argb, alpha = true, className = "style-color", disabled = !enabled,
                onChange = { set(StyleProp.color(it), false) })
        }
        StyleKind.TOGGLE -> div(className = "menu-chips") {
            val on = value == "true"
            button(className = "menu-chip" + if (!on) " on" else "", disabled = !enabled, onClick = { set("false", true) }) { +"Off" }
            button(className = "menu-chip" + if (on) " on" else "", disabled = !enabled, onClick = { set("true", true) }) { +"On" }
        }
        StyleKind.CHOICE -> if (prop == StyleProp.FONT) {
            val files = FontLibrary.fonts
            select(value = value, className = "font-select", disabled = !enabled, key = part,
                searchable = files.size >= 6, searchPlaceholder = "Find a font", placeholder = "Missing font",
                onChange = { set(it.value, true) }) {
                for ((key, title) in prop.choices) option(key) { +title }
                for (file in files) option(file, title = file) { +FontLibrary.title(file) }
            }
        } else div(className = "menu-chips") {
            for ((key, title) in prop.choices) {
                button(className = "menu-chip" + if (value == key) " on" else "", disabled = !enabled, onClick = { set(key, true) }) { +title }
            }
        }
        StyleKind.IMAGE -> {
            val key = "$part/${prop.key}"
            val open = screen.menu.picker == key
            button(className = "menu-chip image-choice" + if (open) " on" else "", title = if (value.isEmpty()) "Choose an image" else value, onClick = {
                screen.finishStyle()
                screen.menu.picker = if (open) null else key
                screen.menu.notice = null
                screen.refreshMenu()
            }) {
                if (value.isNotEmpty()) img(TextureLibrary.src(value), className = "image-chip-thumb", alt = value)
                span(className = "image-name") { +value.ifEmpty { "None" } }
            }
        }
    }
}

/** Choosing how the name shows turns the name on again when the Name chip had hidden it. */
private fun showName(screen: HudEditorScreen, target: EditorTarget) {
    val key = SkyBlockHud.statFor(target)?.name ?: return
    val settings = screen.settings
    if (key in settings.hiddenStatNames) screen.configure(settings.copy(hiddenStatNames = settings.hiddenStatNames - key))
}

/** Colors without a fixed default follow the stat color, otherwise white. */
private fun automatic(target: EditorTarget): Int {
    val tint = when {
        target === VanillaHud.experienceBar -> ExperienceStyle.XP_COLOR
        target === VanillaHud.experienceLevel -> ExperienceStyle.LEVEL_COLOR
        else -> SkyBlockHud.statFor(target)?.color ?: return -1
    }
    return StyleProp.argb(tint) ?: -1
}
