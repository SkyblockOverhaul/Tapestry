package net.sbo.tapestry.editor

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.data.LayoutStore
import net.sbo.tapestry.textures.TextureLibrary
import net.sbo.weaveui.core.dom.VComponent
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.modal
import net.sbo.weaveui.fabric.WeaveUIScreen

/**
 * Opens on /tapestry while the layout file cannot be read. Tapestry then stays off and never writes over the file.
 * Restore backup puts back the last layout that was read fine and opens the editor once it is loaded.
 * The broken file stays next to it as `layout.json.broken-<time>`.
 */
internal class BrokenScreen : WeaveUIScreen(
    Component.literal("Tapestry"),
    VComponent(brokenPrompt, Unit, null),
    listOf("tapestry:editor.css")
)

private val brokenPrompt = component("TapestryBroken") {
    var restoring by useState(false)
    var failed by useState(false)
    val close = { Minecraft.getInstance().gui.setScreen(null) }
    val backup = LayoutStore.hasBackup()
    modal(open = true, onClose = close, className = "editor-help enable-prompt") {
        div(className = "help-header") {
            div(className = "help-title") { +"Layout cannot be read" }
        }
        div(className = "enable-body") {
            div(className = "help-detail") {
                +"Tapestry could not read config/tapestry/layout.json. It stays off and leaves the file as it is. Details are in the log."
            }
            if (backup) div(className = "help-detail") {
                +"A backup of the last layout that was read fine exists. Restoring it keeps the broken file as layout.json.broken."
            } else div(className = "help-detail") {
                +"No backup exists yet. Fix the file or move it away to start with a fresh layout."
            }
            if (failed) div(className = "help-detail enable-blocked") { +"The backup could not be restored. See the log." }
        }
        div(className = "enable-actions") {
            button(className = "enable-later", onClick = { TextureLibrary.open(LayoutStore.folder) }) { +"Open folder" }
            button(className = "enable-later", onClick = { close() }) { +"Close" }
            button(className = "help-close", disabled = !backup || restoring, onClick = {
                restoring = true
                failed = false
                Tapestry.restoreBackup { restored ->
                    restoring = false
                    failed = !restored
                }
            }) { +if (restoring) "Restoring..." else "Restore backup" }
        }
    }
}
