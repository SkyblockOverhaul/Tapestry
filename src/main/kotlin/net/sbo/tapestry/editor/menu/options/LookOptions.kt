package net.sbo.tapestry.editor.menu.options

import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.editor.chip
import net.sbo.tapestry.editor.features.Feature
import net.sbo.tapestry.skyblock.SkyBlockHud
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.text.ActionBarText
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div

internal fun NodeBuilder.offer(screen: HudEditorScreen, target: EditorTarget, open: (EditorTarget?) -> Unit) {
    val feature = Feature.of(target) ?: return
    choice("Look", feature.detail, false, { on ->
        screen.configure(feature.switch(screen.settings, on))
        open(feature.target ?: target)
    })
}

/**
 * The two things the action bar can become, both always in sight. Stats are own elements, so they get a button that leads to them. The
 * rest of the text keeps the vanilla look or takes an own one, whether the stats are on or not.
 */
internal fun NodeBuilder.actionBar(screen: HudEditorScreen, open: (EditorTarget?) -> Unit) {
    fun apply(change: (EditorSettings) -> EditorSettings) {
        screen.configure(change(screen.settings))
        open(VanillaHud.actionBar)
    }
    val prefs = screen.settings
    choice("Stats", "Health, Defense, Mana and more as own elements", prefs.statBars, { on -> apply { it.copy(statBars = on) } }) {
        chip("Edit", hint = "Open the settings of the first stat") { open(SkyBlockHud.stats.firstOrNull()) }
    }
    choice("Text", if (prefs.statBars) "What the stats leave over, in an own font and color" else "The action bar in an own font and color",
        prefs.customActionBar, { on -> apply { ActionBarText.toggle(it, on) } })
}

private fun NodeBuilder.choice(title: String, detail: String, on: Boolean, set: (Boolean) -> Unit, edit: (NodeBuilder.() -> Unit)? = null) {
    div(className = "menu-choice" + if (on) " on" else "") {
        div(className = "menu-choice-head") {
            div(className = "menu-choice-title") { +title }
            if (on) edit?.invoke(this)
            div(className = "menu-chips") {
                chip("Vanilla", !on, "$title like Minecraft shows it") { if (on) set(false) }
                chip("Custom", on, "Own look") { if (!on) set(true) }
            }
        }
        div(className = "menu-choice-detail") { +detail }
    }
}
