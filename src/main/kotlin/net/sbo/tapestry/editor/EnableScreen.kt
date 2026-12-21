package net.sbo.tapestry.editor

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.Tapestry
import net.sbo.weaveui.core.dom.VComponent
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.modal
import net.sbo.weaveui.fabric.WeaveUIScreen

/**
 * Opens on /tapestry while Tapestry is off. Enabling replaces it with the editor once the layout is ready.
 * An attached host stores the switch. The look is always the Tapestry look.
 */
internal class EnableScreen : WeaveUIScreen(
    Component.literal("Tapestry"),
    VComponent(prompt, Unit, null),
    listOf("tapestry:editor.css")
)

private val prompt = component("TapestryEnable") {
    var starting by useState(false)
    val close = { Minecraft.getInstance().gui.setScreen(null) }
    modal(open = true, onClose = close, className = "editor-help enable-prompt") {
        div(className = "help-header") {
            div(className = "help-title") { +"Tapestry is off" }
        }
        div(className = "enable-body") {
            div(className = "help-label") { +"Edit your whole HUD in one place" }
            div(className = "help-detail") {
                +"Move, resize and restyle Minecraft and SkyBlock elements. Each account keeps its own layout."
            }
            Tapestry.sourceLabel?.let { label ->
                div(className = "help-detail") { +"Your $label positions stay saved. Turning Tapestry off restores them." }
            }
            div(className = "help-detail") { +"Turn it off again in the editor settings." }
        }
        val blocked = Tapestry.blocked
        if (blocked != null) div(className = "help-detail enable-blocked") { +blocked }
        div(className = "enable-actions") {
            button(className = "enable-later", onClick = { close() }) { +"Not now" }
            button(className = "help-close", disabled = starting || blocked != null, onClick = {
                starting = true
                Tapestry.switch(true, open = true)
            }) { +if (starting) "Starting..." else "Enable Tapestry" }
        }
    }
}
