package net.sbo.tapestry.editor

import net.sbo.tapestry.api.EditorSettings
import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.HypixelLocation
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.data.ProfileIndex
import net.sbo.tapestry.data.SavedProfile
import net.sbo.tapestry.skyblock.TabWidgets
import net.sbo.tapestry.textures.FontLibrary
import net.sbo.tapestry.textures.TextureLibrary
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.img
import net.sbo.weaveui.core.dsl.input
import net.sbo.weaveui.core.dsl.modal
import net.sbo.weaveui.core.dsl.scroll
import net.sbo.weaveui.core.dsl.select
import net.sbo.weaveui.core.dsl.span

/** Settings for Tapestry itself. Element options stay in the element menu. */
internal fun NodeBuilder.editorPreferences(screen: HudEditorScreen, close: () -> Unit) {
    modal(open = true, onClose = close, className = "editor-help editor-preferences") {
        div(className = "help-header") {
            div(className = "help-title") { +"Tapestry settings" }
            button(className = "help-close", title = "Close settings (Esc)", onClick = { close() }) { +"Close" }
        }
        scroll(className = "help-body weaveui-autohide") {
            group("Layout profiles") {
                profileControls(screen)
                templateControls(screen, key = screen.templateDrop)
            }
            group("HUDs") {
                setting("Extra HUDs", "Inventory rows, worn armor, equipment and an own tab list. Equipment shows after opening /equipment once.") {
                    div(className = "menu-chips") {
                        val prefs = screen.settings
                        hudChip(screen, "Inventory", prefs.inventoryHud) { it.copy(inventoryHud = !it.inventoryHud) }
                        hudChip(screen, "Armor", prefs.armorHud) { it.copy(armorHud = !it.armorHud) }
                        hudChip(screen, "Equipment", prefs.equipmentHud) { it.copy(equipmentHud = !it.equipmentHud) }
                        hudChip(screen, "Tab list", prefs.customTabList) { it.copy(customTabList = !it.customTabList) }
                    }
                }
                setting("Tab widgets", "Add a movable line from the SkyBlock player list.") {
                    val active = screen.settings.tabWidgets
                    select(value = null, placeholder = "Add widget", className = "widget-select", onChange = {
                        screen.configure(screen.settings.copy(tabWidgets = active + it.value, vanilla = true))
                        close()
                    }) {
                        for (section in TabWidgets.choices) option(section.name, section.title, disabled = section.name in active)
                    }
                }
            }
            group("Tapestry") {
                setting("Fonts", "Drop TTF or OTF files on the editor or add them to the fonts folder.") {
                    button(className = "help-close", onClick = { TextureLibrary.open(FontLibrary.dir) }) { +"Open folder" }
                }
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
}

private fun NodeBuilder.group(title: String, children: NodeBuilder.() -> Unit) {
    div(className = "help-section") {
        div(className = "help-heading") { +title }
        children()
    }
}

/** Switches one extra HUD. Turning it on also turns the Vanilla source on, else the editor would not list it. */
private fun NodeBuilder.hudChip(screen: HudEditorScreen, title: String, on: Boolean, change: (EditorSettings) -> EditorSettings) {
    button(className = "menu-chip" + if (on) " on" else "", title = (if (on) "Hide " else "Show ") + title, onClick = {
        val next = change(screen.settings)
        screen.configure(if (on) next else next.copy(vanilla = true))
    }) { +title }
}

/**
 * The profile list. A click on a name loads it, the highlighted one is active and every change saves into it.
 * New asks for a name and whether to start from the current or the default HUD. Rename and delete sit on each row.
 * Delete needs a second click. The active profile cannot be deleted.
 */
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

    fun usable(own: String?) = ProfileIndex.valid(trimmed) && (trimmed == own || trimmed !in names)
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
            onInput = { name = it.value.take(32) }, onKeyDown = { if (it.key == "Enter") submit() })
        if (trimmed.isNotEmpty() && !usable(own)) span(className = "profile-taken") { +"Name in use" }
    }

    div(className = "profile-list") {
        for (entry in names) {
            val active = entry == state.current
            div(className = "profile-row" + if (active) " on" else "", key = entry) {
                if (renaming == entry) {
                    nameInput(entry) { rename(entry) }
                    button(className = "help-close", disabled = !usable(entry), onClick = { rename(entry) }) { +"Save" }
                    button(className = "menu-chip", onClick = { renaming = null }) { +"Cancel" }
                    return@div
                }
                button(className = "profile-pick", title = if (active) "Your changes save into this profile" else "Load $entry",
                    onClick = { if (!active) Tapestry.switchProfile(entry) }) { +entry }
                if (active) span(className = "profile-state") { +"Active" }
                button(className = "menu-icon", title = "Rename", onClick = {
                    name = entry
                    renaming = entry
                    deleting = null
                    adding = false
                }) { img("tapestry:icons/rename.svg", className = "glyph", alt = "Rename") }
                if (deleting == entry) {
                    button(className = "preference-off armed", onClick = {
                        Tapestry.deleteProfile(entry)
                        if (bound == entry) bound = null
                        deleting = null
                    }) { +"Delete" }
                    button(className = "menu-chip", onClick = { deleting = null }) { +"Keep" }
                } else {
                    button(className = "menu-icon", disabled = active, title = if (active) "Load another profile to delete this one" else "Delete",
                        onClick = { deleting = entry }) { img("tapestry:icons/delete.svg", className = "glyph", alt = "Delete") }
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
                    button(className = "menu-chip" + if (!blank) " on" else "", title = "Your HUD as it looks right now", onClick = { blank = false }) { +"Current HUD" }
                    button(className = "menu-chip" + if (blank) " on" else "", title = "Default positions and styles", onClick = { blank = true }) { +"Default HUD" }
                }
                button(className = "help-close", disabled = !usable(null), onClick = { create() }) { +"Create" }
                button(className = "menu-chip", onClick = { adding = false }) { +"Cancel" }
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
        setting("On this island", "Profile to load when you enter " + mode.replace('_', ' ') + ".") {
            select(value = bound.orEmpty(), className = "widget-select", onChange = {
                bound = it.value.ifEmpty { null }
                Tapestry.bindIsland(mode, bound)
            }) {
                option("", "Last used")
                for (entry in names) option(entry, entry, title = entry)
            }
        }
    }
}

private fun NodeBuilder.setting(heading: String, detail: String, control: NodeBuilder.() -> Unit) {
    div(className = "help-item preference") {
        div(className = "help-copy") {
            div(className = "help-label") { +heading }
            div(className = "help-detail") { +detail }
        }
        div(className = "preference-control") { control() }
    }
}
