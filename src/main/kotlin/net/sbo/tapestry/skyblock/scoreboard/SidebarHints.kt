package net.sbo.tapestry.skyblock.scoreboard

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.ChatScreen
import net.sbo.tapestry.element.KeyedDocument
import net.sbo.tapestry.skyblock.Election
import net.sbo.tapestry.skyblock.ServerIcons.tinted
import net.sbo.weaveui.core.dsl.div

/** Tells what a line of the scoreboard does or means while the mouse is over it in the open chat. */
internal class SidebarHints(private val hovered: (x: Double, y: Double) -> Pair<Section, String>?) {
    private val document = KeyedDocument()

    fun install() {
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen !is ChatScreen) return@register
            //#if MC >= 26.4
            //$$ ScreenEvents.afterExtract(screen).register { _, ctx -> draw(ctx) }
            //#else
            ScreenEvents.afterExtract(screen).register { _, ctx, _, _, _ -> draw(ctx) }
            //#endif
            ScreenEvents.remove(screen).register { document.release() }
        }
    }

    private fun draw(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        val window = mc.window
        val x = mc.mouseHandler.getScaledXPos(window)
        val y = mc.mouseHandler.getScaledYPos(window)
        val (section, text) = hovered(x, y) ?: return
        val lines = lines(section, text).ifEmpty { return }
        val hud = document.get(lines) {
            div(className = "board-hint") { for (line in lines) div { tinted(line, null) } }
        }
        ctx.nextStratum()
        hud.draw(ctx, (x - hud.width - GAP).toFloat().coerceAtLeast(0f), (y - hud.height / 2).toFloat().coerceIn(0f, maxOf(0f, window.guiScaledHeight - hud.height)))
    }

    private fun lines(section: Section, text: String): List<String> {
        val perk = Election.result?.takeIf { LineFormat.perk(text) }?.let { result ->
            (result.mayor?.perks.orEmpty() + result.minister?.perks.orEmpty()).firstOrNull { text.startsWith("- " + it.name) }
        }
        val command = SidebarClicks.command(section, text)?.let { "\u00a7eClick for /$it" }
        return listOfNotNull(perk?.text?.ifEmpty { null }, command)
    }

    private companion object {
        const val GAP = 6
    }
}
