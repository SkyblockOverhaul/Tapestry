package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.data.SavedProfile
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.menu.limited
import net.sbo.tapestry.editor.menuIcon
import net.sbo.tapestry.library.FontLibrary
import net.sbo.tapestry.library.TextureLibrary
import net.sbo.tapestry.skyblock.HypixelLocation
import net.sbo.tapestry.skyblock.area.Area
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.input
import net.sbo.weaveui.core.dsl.select
import net.sbo.weaveui.core.dsl.span

internal fun NodeBuilder.editorPreferences(screen: HudEditorScreen, close: () -> Unit) {
    settingsWindow("Tapestry settings", close) {
        group("Layout profiles") {
            profileControls(screen)
            templateControls(screen, key = screen.templateDrop)
        }
        group("Ready looks") { presetOptions(screen) }
        group("Tapestry") {
            setting("Fonts", "Drop TTF or OTF files on the editor or add them to the fonts folder.") {
                button(className = "help-close", title = "Opens the folder with your fonts", onClick = { TextureLibrary.open(FontLibrary.dir) }) { +"Open folder" }
            }
            screen.fontNotice?.let { div(className = "image-hint warn") { +it } }
            val restore = Tapestry.sourceLabel?.let { "Your $it positions come back." } ?: "Minecraft draws its normal HUD."
            setting("Turn off Tapestry", "Stops all HUD changes. $restore Your layout stays saved for later.") {
                button(className = "preference-off", onClick = {
                    screen.onClose()
                    Tapestry.switch(false)
                }) { +"Turn off" }
            }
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
    var blank by useState(false)
    var renaming by useState<String?>(null)
    var deleting by useState<String?>(null)
    var name by useState("")
    var bound by useState(HypixelLocation.island?.let { Tapestry.profiles.islands[it] })
    val state = Tapestry.profiles
    val names = state.names
    val trimmed = name.trim()

    fun usable(own: String?) = trimmed == own || state.free(trimmed)
    fun create() {
        if (usable(null)) Tapestry.switchProfile(trimmed, create = true, imported = if (blank) SavedProfile.blank(screen.settings) else null)
    }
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
        div(className = "profile-form") {
            div(className = "profile-actions") { nameInput(null, ::create) }
            div(className = "profile-actions") {
                span(className = "help-detail") { +"Start with" }
                div(className = "menu-chips") {
                    chip("Current HUD", !blank, "Your HUD as it looks right now") { blank = false }
                    chip("Default HUD", blank, "Default positions and styles") { blank = true }
                }
                button(className = "help-close", disabled = !usable(null), onClick = { create() }) { +"Create" }
                chip("Cancel") { adding = false }
            }
        }
    } else {
        button(className = "profile-new", onClick = {
            name = state.freeName()
            blank = false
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
