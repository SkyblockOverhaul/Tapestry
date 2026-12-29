package net.sbo.tapestry.editor.settings

import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.data.Preset
import net.sbo.tapestry.data.SavedProfile
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.menu.limited
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.input
import net.sbo.weaveui.core.dsl.span

internal data class NewProfileProps(val screen: HudEditorScreen, val cancel: () -> Unit)

/** What a new profile can start as. A null [load] copies the current HUD. */
private class Start(val title: String, val detail: String, val load: ((HudEditorScreen) -> SavedProfile)? = null)

private val starts = listOf(
    Start("Current HUD", "A copy of your HUD as it looks right now."),
    Start("Default HUD", "Default positions and styles.") { SavedProfile.blank(it.settings) }
) + Preset.entries.map { preset -> Start(preset.title, preset.detail) { preset.load(it.settings) } }

private val ready = Preset.entries.map { it.title }

/** The name follows the chosen start until the user types an own one. */
internal val newProfile = component<NewProfileProps>("NewProfile") { (screen, cancel) ->
    val state = Tapestry.profiles
    var start by useState(starts.first())
    var typed by useState<String?>(null)
    val suggested = if (start.title in ready) generateSequence(1) { it + 1 }.map { if (it == 1) start.title else "${start.title} $it" }.first(state::free) else state.freeName()
    val name = typed ?: suggested
    val usable = state.free(name.trim())

    fun create() {
        if (usable) Tapestry.switchProfile(name.trim(), create = true, imported = start.load?.invoke(screen))
    }

    div(className = "profile-form") {
        div(className = "profile-actions") {
            input(className = "search profile-name", value = name, placeholder = "Profile name", onInput = { typed = it.value.limited(32) },
                onKeyDown = { if (it.key == "Enter") create() })
            if (name.isNotBlank() && !usable) span(className = "profile-taken") { +"Name in use" }
            button(className = "help-close", disabled = !usable, onClick = { create() }) { +"Create" }
            chip("Cancel") { cancel() }
        }
        div(className = "help-detail") { +"Start with" }
        div(className = "start-list") {
            for (choice in starts) button(className = "start-card" + if (choice === start) " on" else "", key = choice.title, onClick = { start = choice }) {
                div(className = "help-label") { +choice.title }
                div(className = "help-detail") { +choice.detail }
            }
        }
    }
}
