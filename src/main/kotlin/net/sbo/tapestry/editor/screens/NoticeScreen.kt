package net.sbo.tapestry.editor.screens

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.sbo.weaveui.core.dom.VComponent
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.button
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.fabric.WeaveUIScreen

/** Opens from Mod Menu while the editor cannot. [text] says why. */
internal class NoticeScreen(text: String, private val parent: Screen?) : WeaveUIScreen(
    Component.literal("Tapestry"),
    VComponent(notice, text, null),
    listOf("tapestry:editor.css")
) {
    override fun onClose() = Minecraft.getInstance().gui.setScreen(parent)
}

private val notice = component<String>("TapestryNotice") { text ->
    val close = { Minecraft.getInstance().gui.screen()?.onClose() ?: Unit }
    promptWindow("Tapestry", close) {
        div(className = "enable-body") {
            div(className = "help-detail") { +text }
        }
        div(className = "enable-actions") {
            button(className = "help-close", onClick = { close() }) { +"Back" }
        }
    }
}
