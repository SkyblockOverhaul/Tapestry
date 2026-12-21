package net.sbo.tapestry.editor

import net.sbo.tapestry.api.HudEditorScreen
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.HypixelLocation
import net.sbo.tapestry.data.ProfileIndex
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.input
import net.sbo.tapestry.skyblock.TabWidgets
import net.sbo.tapestry.textures.FontLibrary
import net.sbo.tapestry.textures.TextureLibrary
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.modal
import net.sbo.weaveui.core.dsl.scroll
import net.sbo.weaveui.core.dsl.select

/** Settings for Tapestry itself. Element options stay in the element menu. */
internal fun NodeBuilder.editorPreferences(screen: HudEditorScreen, close: () -> Unit) {
    modal(open = true, onClose = close, className = "editor-help editor-preferences") {
        div(className = "help-header") {
            div(className = "help-title") { +"Tapestry settings" }
            button(className = "help-close", title = "Close settings (Esc)", onClick = { close() }) { +"Close" }
        }
        scroll(className = "help-body weaveui-autohide") {
            div(className = "help-section") {
                div(className = "help-heading") { +"General" }
                profileControls()
                templateControls(screen, key = screen.templateDrop)
                setting("Tab widgets", "Add a movable line from the SkyBlock player list.") {
                    val active = screen.settings.tabWidgets
                    select(value = null, placeholder = "Add widget", className = "widget-select", onChange = {
                        screen.configure(screen.settings.copy(tabWidgets = active + it.value, vanilla = true))
                        close()
                    }) {
                        for (section in TabWidgets.choices) option(section.name, section.title, disabled = section.name in active)
                    }
                }
                setting("Inventory HUD", "Show the three inventory rows above the hotbar in SkyBlock.") {
                    val enabled = screen.settings.inventoryHud
                    button(className = "help-close", onClick = {
                        screen.configure(screen.settings.copy(inventoryHud = !enabled, vanilla = screen.settings.vanilla || !enabled))
                    }) { +if (enabled) "Disable" else "Enable" }
                }
                setting("Armor HUD", "Show your four equipped armor pieces in SkyBlock.") {
                    val enabled = screen.settings.armorHud
                    button(className = "help-close", onClick = {
                        screen.configure(screen.settings.copy(armorHud = !enabled, vanilla = screen.settings.vanilla || !enabled))
                    }) { +if (enabled) "Disable" else "Enable" }
                }
                setting("Equipment HUD", "Show your four SkyBlock equipment slots after opening /equipment.") {
                    val enabled = screen.settings.equipmentHud
                    button(className = "help-close", onClick = {
                        screen.configure(screen.settings.copy(equipmentHud = !enabled, vanilla = screen.settings.vanilla || !enabled))
                    }) { +if (enabled) "Disable" else "Enable" }
                }
                setting("Fonts", "Drop TTF or OTF files on the editor or add them to the fonts folder.") {
                    button(className = "help-close", onClick = { TextureLibrary.open(FontLibrary.dir) }) { +"Open folder" }
                }
                val restore = Tapestry.sourceLabel?.let { "Your $it positions come back." } ?: "Minecraft draws its normal HUD."
                setting("Tapestry", "Turn off to stop all HUD changes. $restore Your layout stays saved for later.") {
                    button(className = "preference-off", onClick = {
                        screen.onClose()
                        Tapestry.switch(false)
                    }) { +"Turn off" }
                }
            }
        }
    }
}

private val profileControls = component("ProfileControls") {
    var copying by useState(false)
    var name by useState("")
    var bound by useState(HypixelLocation.island?.let { Tapestry.profiles.islands[it] })
    val state = Tapestry.profiles
    val current = state.current
    val names = (state.others.keys + current).sortedBy { it.lowercase() }
    setting("Layout profile", "Each profile keeps its own positions and styles.") {
        div(className = "profile-actions") {
            select(value = current, className = "widget-select", onChange = { Tapestry.switchProfile(it.value) }) {
                for (entry in names) option(entry, entry, title = entry)
            }
            button(className = "menu-chip", onClick = { copying = !copying }) { +if (copying) "Cancel" else "Copy" }
        }
    }
    if (copying) {
        val trimmed = name.trim()
        div(className = "profile-actions") {
            input(className = "search profile-name", value = name, placeholder = "New profile name",
                onInput = { name = it.value.take(32) })
            button(className = "help-close", disabled = !ProfileIndex.valid(trimmed) || trimmed in names,
                onClick = { Tapestry.switchProfile(trimmed, create = true) }) { +"Create copy" }
        }
    }
    val mode = HypixelLocation.island
    if (mode != null && names.size > 1) {
        setting("On this island", "Layout to load when entering " + mode.replace('_', ' ') + ".") {
            select(value = bound.orEmpty(), className = "widget-select", onChange = {
                bound = it.value.ifEmpty { null }
                Tapestry.bindIsland(mode, bound)
            }) {
                option("", "Automatic")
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
