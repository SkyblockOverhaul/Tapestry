package net.sbo.tapestry.editor.menu.style

import kotlin.math.roundToInt
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StyleKind
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.menu.color.ColorSpread
import net.sbo.tapestry.editor.menu.color.StyleColors
import net.sbo.tapestry.editor.menu.color.colorChoice
import net.sbo.tapestry.editor.menu.limited
import net.sbo.tapestry.element.free.CustomTexts
import net.sbo.tapestry.element.free.FreeElements
import net.sbo.tapestry.element.free.FreeLayers
import net.sbo.tapestry.library.FontLibrary
import net.sbo.tapestry.library.TextureLibrary
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.skyblock.pet.PetFeed
import net.sbo.tapestry.skyblock.pet.data.PetTier
import net.sbo.tapestry.skyblock.pet.view.PetLooks
import net.sbo.tapestry.skyblock.scoreboard.Section
import net.sbo.tapestry.skyblock.text.CodeChoice
import net.sbo.tapestry.skyblock.text.ColorCodes
import net.sbo.tapestry.skyblock.text.Placeholder
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.experience.ExperienceStyle
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.input
import net.sbo.weaveui.core.dsl.numberInput
import net.sbo.weaveui.core.dsl.select
import net.sbo.weaveui.core.dsl.slider
import net.sbo.weaveui.core.dsl.span

/**
 * The control for one property, chosen by its [StyleKind]. Sliders, colors and texts preview live, everything else saves at once.
 *
 * @param value The shown value, stored or default. An empty length shows the size of the element.
 * @param base The default. Choosing it by hand stores nothing, like the reset button.
 * @param limit The largest length. It can be below the one of the property, like for the corners of a flat bar.
 */
internal fun NodeBuilder.styleControl(
    screen: HudEditorScreen,
    target: EditorTarget,
    part: String,
    prop: StyleProp,
    value: String,
    base: String?,
    enabled: Boolean,
    limit: Int
) {
    fun set(text: String, commit: Boolean) {
        screen.restyle(target, part, prop, if (commit && text.equals(base, ignoreCase = true)) null else text, commit)
        if (prop == StyleProp.LABEL) showName(screen, target)
    }
    when (prop.kind) {
        StyleKind.TEXT -> {
            val lines = prop == StyleProp.CUSTOM_TEXT || prop == StyleProp.ALPHA_TEXT
            val customLines = CustomTexts.owns(target) || part == Section.CUSTOM.part && lines
            val hint = when {
                prop == StyleProp.ELEMENT_NAME -> FreeLayers.kindOf(target)?.defaultName(target).orEmpty()
                prop == StyleProp.PREFIX -> "Default label"
                customLines -> "Line 1 | &aLine 2"
                prop == StyleProp.ALPHA_TEXT -> "Like above"
                else -> "Server text"
            }
            val limitChars = when {
                prop == StyleProp.ELEMENT_NAME -> FreeElements.MAX_NAME
                prop == StyleProp.PREFIX -> 40
                else -> 240
            }
            fun NodeBuilder.field() = input(className = "search section-text", placeholder = hint, value = value,
                onInput = { screen.restyle(target, part, prop, it.value.limited(limitChars).ifEmpty { null }, false) })
            if (!lines) return field()
            div(className = "text-edit") {
                field()
                div(className = "text-adds") {
                    select(value = null, placeholder = "+ Value", className = "widget-select value-select", searchable = true,
                        searchPlaceholder = "Find a value", onChange = { event ->
                            val text = (if (ColorCodes.endsWithCode(value)) value + event.value else value.trimEnd() + " " + event.value).trimStart()
                            if (text.length <= limitChars) set(text, true)
                        }) {
                        for (entry in Placeholder.entries) option(entry.token, entry.title, title = entry.hint)
                    }
                    select(value = null, placeholder = "+ Color", className = "widget-select value-select",
                        onChange = { if (value.length + it.value.length <= limitChars) set(value + it.value, true) }) {
                        for (entry in CodeChoice.entries) option(entry.code, entry.label, title = entry.code)
                    }
                }
            }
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
        StyleKind.COLOR -> colorChoice(value, automatic(target, prop), disabled = !enabled,
            spread = ColorSpread(screen, StyleColors.Place(target.editorId, part, prop)), onPick = ::set)
        StyleKind.TOGGLE -> div(className = "menu-chips") {
            val on = value == "true"
            chip("Off", !on, disabled = !enabled) { set("false", true) }
            chip("On", on, disabled = !enabled) { set("true", true) }
        }
        StyleKind.CHOICE -> if (prop == StyleProp.FONT) {
            val files = FontLibrary.fonts
            select(value = value, className = "font-select", disabled = !enabled, key = part,
                searchable = files.size >= 6, searchPlaceholder = "Find a font", placeholder = "Missing font",
                onChange = { set(it.value, true) }) {
                for ((key, title) in prop.choices) option(key) { +title }
                for (file in files) option(file, title = file) { +FontLibrary.title(file) }
            }
        } else if (prop.choices.size > MAX_CHIPS) select(value = value, className = "font-select", disabled = !enabled, key = "$part/${prop.key}", onChange = { set(it.value, true) }) {
            for ((key, title) in prop.choices) option(key) { +title }
        } else div(className = "menu-chips") {
            for ((key, title) in prop.choices) {
                chip(title, value == key, StyleHints.choice(prop, key), !enabled) { set(key, true) }
            }
        }
        StyleKind.IMAGE -> {
            val key = "$part/${prop.key}"
            val open = screen.menu.picker == key
            button(className = "menu-chip image-choice" + if (open) " on" else "", title = if (value.isEmpty()) "Choose an image" else value, onClick = {
                screen.finishStyle()
                screen.menu.picker = if (open) null else key
                screen.menu.showPicker = !open
                screen.menu.notice = null
                screen.refreshMenu()
            }) {
                if (value.isNotEmpty()) img(TextureLibrary.src(value), className = "image-chip-thumb", alt = value)
                span(className = "image-name") { +value.ifEmpty { "None" } }
            }
        }
    }
}

private fun showName(screen: HudEditorScreen, target: EditorTarget) {
    val key = SkyBlockHud.statFor(target)?.name ?: return
    val settings = screen.settings
    if (key in settings.hiddenStatNames) screen.configure(settings.copy(hiddenStatNames = settings.hiddenStatNames - key))
}

/** More choices than this do not fit beside each other. */
private const val MAX_CHIPS = 6

/** The ARGB color an element shows while none is stored, white for elements without an own one. */
internal fun automatic(target: EditorTarget, prop: StyleProp? = null): Int {
    val tint = when {
        prop == StyleProp.PET_DISC_COLOR -> PetLooks.disc(PetFeed.tracker.current?.shownTier ?: PetTier.LEGENDARY)
        target === VanillaHud.experienceBar -> ExperienceStyle.XP_COLOR
        target === VanillaHud.experienceLevel -> ExperienceStyle.LEVEL_COLOR
        target === SkyBlockHud.pet -> (PetFeed.tracker.current?.shownTier ?: PetTier.LEGENDARY).color
        else -> SkyBlockHud.statFor(target)?.color ?: return -1
    }
    return StyleProp.argb(tint) ?: -1
}
