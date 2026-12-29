package net.sbo.tapestry.editor.menu.options

import net.minecraft.client.Minecraft
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.style.StyleProp
import net.sbo.tapestry.style.Looks
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.chat.ChatLook
import net.sbo.tapestry.vanilla.chat.ChatStyle
import net.sbo.weaveui.core.dom.component
import net.sbo.weaveui.core.dsl.NodeBuilder
import net.sbo.weaveui.core.dsl.div
import net.sbo.weaveui.core.dsl.slider
import net.sbo.weaveui.core.dsl.span

private const val MIN = 40
private const val RANGE = ChatStyle.VANILLA_WIDTH - MIN

/** The width is only here so the slider draws again after a change. */
private data class WidthView(val screen: HudEditorScreen, val width: Int)

/** Up to 320 it is the option of Minecraft itself, so both always agree. Tapestry only adds what goes beyond. */
internal fun NodeBuilder.chatWidth(screen: HudEditorScreen) = widthRow(WidthView(screen, ChatLook.width()))

private val widthRow = component<WidthView>("ChatWidth") { (screen, value) ->
    val options = Minecraft.getInstance().options

    fun store(width: Int, commit: Boolean) {
        options.chatWidth().set(((width - MIN + 0.5) / RANGE).coerceIn(0.0, 1.0))
        val wide = if (width > ChatStyle.VANILLA_WIDTH) width.toString() else null
        screen.restyle(VanillaHud.chat, Looks.FRAME, StyleProp.CHAT_WIDTH, wide, commit)
        screen.refreshMenu()
    }

    div(className = "style-row") {
        span(className = "style-label", title = "Up to 320px it is the same as Chat Width in the options of Minecraft") { +"Width" }
        div(className = "style-control") {
            slider(value = value, min = MIN, max = ChatLook.widest(), className = "style-slider", onChange = { store(it, false) }, onChangeEnd = {
                store(ChatLook.width(), true)
                options.save()
            })
            span(className = "twitch-percent", style = "margin-left: 5px;") { +"${value}px" }
        }
    }
}
