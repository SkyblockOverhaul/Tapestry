package net.sbo.tapestry.editor.screens

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.sbo.tapestry.editor.settings.hiderWindow
import net.sbo.weaveui.core.dom.VComponent
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.fabric.WeaveUIScreen

/** Opens on a Shift right click on a chat line and goes back to the chat after it. [start] is the text for messages like that one. */
internal class ChatHideScreen(start: String, private val parent: Screen?) : WeaveUIScreen(
    Component.literal("Hide messages"),
    VComponent(window, start, null),
    listOf("tapestry:editor.css")
) {
    override fun onClose() = Minecraft.getInstance().gui.setScreen(parent)
}

private val window = component<String>("TapestryHide") { start ->
    hiderWindow(start) { Minecraft.getInstance().gui.screen()?.onClose() }
}
