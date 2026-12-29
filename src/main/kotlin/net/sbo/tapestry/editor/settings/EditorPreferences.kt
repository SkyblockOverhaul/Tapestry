package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.EditorPanel
import net.sbo.tapestry.editor.EditorWindow
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.menu.limited
import net.sbo.tapestry.editor.menuIcon
import net.sbo.tapestry.editor.switch
import net.sbo.tapestry.library.FontLibrary
import net.sbo.tapestry.library.TextureLibrary
import net.sbo.tapestry.library.font.GameFont
import net.sbo.tapestry.skyblock.HypixelLocation
import net.sbo.tapestry.skyblock.area.Area
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.input
import net.sbo.weaveui.core.dsl.select
import net.sbo.weaveui.core.dsl.span

internal fun NodeBuilder.editorPreferences(panel: EditorPanel, close: () -> Unit) {
    val screen = panel.screen
    val current = panel.settingsTab
    settingsWindow("Tapestry settings", close, "editor-preferences tabbed", current, {
        div(className = "menu-chips settings-tabs") {
            for (tab in SettingsTab.entries) chip(tab.title, tab == current, tab.hint, key = tab.name) { panel.settings(tab) }
        }
    }) {
        when (current) {
            SettingsTab.PROFILES -> {
                div(className = "help-detail color-note") { +"Every profile is a full HUD. A new one can start from a ready look like Minimal or Glass." }
                profileControls(screen)
                templateControls(screen, key = screen.templateDrop)
            }
            SettingsTab.LOOK -> {
                fontOptions(screen)
                group("Your colors") { colorOptions(panel) }
            }
            SettingsTab.GENERAL -> general(panel)
        }
    }
}

private fun NodeBuilder.general(panel: EditorPanel) {
    setting("Keybinds", "Shortcuts for the scoreboard, Spotify and single elements.") {
        button(className = "help-close", onClick = { panel.toggle(EditorWindow.KEYBINDS) }) { +"Edit keybinds" }
    }
    val restore = Tapestry.sourceLabel?.let { "Your $it positions come back." } ?: "Minecraft draws its normal HUD."
    setting("Turn off Tapestry", "$restore Your layout stays saved for later.") {
        button(className = "preference-off", onClick = {
            panel.screen.onClose()
            Tapestry.switch(false)
        }) { +"Turn off" }
    }
}

private fun NodeBuilder.fontOptions(screen: HudEditorScreen) {
    setting("Minecraft font", "For menus, chat, tooltips and most mods. Drop a TTF or OTF on the editor to add your own.") {
        div(className = "profile-actions") {
            select(value = GameFont.choice, className = "widget-select game-font", searchable = FontLibrary.fonts.size >= 6,
                searchPlaceholder = "Find a font", placeholder = "Missing font", onChange = { GameFont.choose(it.value) }) {
                option(GameFont.DEFAULT, "Minecraft")
                option(GameFont.INTER, "Inter")
                for (file in FontLibrary.fonts) option(file, title = file) { +FontLibrary.title(file) }
            }
            chip("Folder", hint = "Opens the folder with your fonts") { TextureLibrary.open(FontLibrary.dir) }
        }
    }
    for (notice in listOfNotNull(GameFont.notice, screen.fontNotice)) div(className = "image-hint warn color-note") { +notice }
    if (GameFont.choice != GameFont.DEFAULT) div(className = "invasive") {
        setting("Include mod fonts", "Invasive. Mod menus are not made for another font, so texts can overlap or get cut off.") {
            switch(GameFont.includeMods, "Also replaces the fonts mods register with Minecraft", action = GameFont::toggleMods)
        }
    }
}

internal fun NodeBuilder.group(title: String, children: NodeBuilder.() -> Unit) {
    div(className = "help-section") {
        div(className = "help-heading") { +title }
        children()
    }
}

private val profileControls = component<HudEditorScreen>("ProfileControls") { screen ->
    var adding by useState(false)
    var renaming by useState<String?>(null)
    var deleting by useState<String?>(null)
    var name by useState("")
    var bound by useState(HypixelLocation.island?.let { Tapestry.profiles.islands[it] })
    val state = Tapestry.profiles
    val names = state.names
    val trimmed = name.trim()

    fun usable(own: String?) = trimmed == own || state.free(trimmed)
    fun rename(from: String) {
        if (!usable(from)) return
        if (trimmed != from) Tapestry.renameProfile(from, trimmed)
        if (bound == from) bound = trimmed
        renaming = null
    }
    fun NodeBuilder.nameInput(own: String?, submit: () -> Unit) {
        input(className = "search profile-name", value = name, placeholder = "Profile name", autoFocus = true,
            onInput = { name = it.value.limited(32) }, onKeyDown = { if (it.key == "Enter") submit() })
        if (trimmed.isNotEmpty() && !usable(own)) span(className = "profile-taken") { +"Name in use" }
    }

    div(className = "profile-list") {
        for (entry in names) {
            val active = entry == state.current
            div(className = "profile-row" + if (active) " on" else "", key = entry) {
                if (renaming == entry) {
                    nameInput(entry) { rename(entry) }
                    button(className = "help-close", disabled = !usable(entry), onClick = { rename(entry) }) { +"Save" }
                    chip("Cancel") { renaming = null }
                    return@div
                }
                button(className = "profile-pick", title = if (active) "Your changes save into this profile" else "Load $entry",
                    onClick = { if (!active) Tapestry.switchProfile(entry) }) { span(className = "profile-label") { +entry } }
                if (active) span(className = "profile-state") { +"Active" }
                menuIcon("rename", "Rename") {
                    name = entry
                    renaming = entry
                    deleting = null
                    adding = false
                }
                if (deleting == entry) {
                    button(className = "preference-off armed", onClick = {
                        Tapestry.deleteProfile(entry)
                        if (bound == entry) bound = null
                        deleting = null
                    }) { +"Delete" }
                    chip("Keep") { deleting = null }
                } else {
                    menuIcon("delete", if (active) "Load another profile to delete this one" else "Delete", disabled = active) { deleting = entry }
                }
            }
        }
    }
    if (adding) {
        newProfile(NewProfileProps(screen) { adding = false })
    } else {
        button(className = "profile-new", onClick = {
            renaming = null
            deleting = null
            adding = true
        }) { +"+ New profile" }
    }
    val mode = HypixelLocation.island
    if (mode != null && names.size > 1) {
        val place = Area.ofMode(mode)?.title ?: mode.replace('_', ' ')
        setting("Profile for $place", "Loads by itself every time you come here. Not set uses the profile you picked last.") {
            select(value = bound.orEmpty(), className = "widget-select", onChange = {
                bound = it.value.ifEmpty { null }
                Tapestry.bindIsland(mode, bound)
            }) {
                option("", "Not set (${state.fallback})", title = "Uses ${state.fallback}, the profile you picked last")
                for (entry in names) option(entry, entry, title = entry)
            }
        }
    }
}

internal fun NodeBuilder.setting(heading: String, detail: String, control: NodeBuilder.() -> Unit) {
    div(className = "help-item preference") {
        div(className = "help-copy") {
            div(className = "help-label") { +heading }
            div(className = "help-detail") { +detail }
        }
        div(className = "preference-control") { control() }
    }
}
