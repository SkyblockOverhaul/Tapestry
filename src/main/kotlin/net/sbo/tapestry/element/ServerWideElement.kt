package net.sbo.tapestry.element

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.api.style.StylePart
import net.sbo.tapestry.vanilla.hudElement

/** An element like every other one that also shows outside SkyBlock, like the Twitch chat. It exists only while its feature is on. */
internal class ServerWideElement(private val id: String, private val label: String, private val initial: HudLayout, private val parts: List<StylePart>) {
    var element: WeaveUIElement? = null
        private set

    /** Puts the element above the Minecraft chat. Runs once before Fabric closes the HUD registry. */
    fun install() = HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, Identifier.parse(id), hudElement { ctx, _ ->
        val element = element
        if (element == null || !element.present || !Tapestry.enabled) return@hudElement
        val mc = Minecraft.getInstance()
        element.resolve(HudContext.of(mc.gui.screen()), mc.window.guiScaledWidth, mc.window.guiScaledHeight)
        HudOrder.show(ctx, element)
    })

    /** Creates the element and takes over its style. True when it has to build again. */
    fun update(settings: EditorSettings): Boolean {
        val current = element ?: WeaveUIElement(id, label, initial, parts).also {
            element = it
            it.load()
        }
        return current.look.update(settings.styles[id].orEmpty()) || !current.present
    }

    /** True when the mouse is over the element and it can react. */
    fun hit(x: Double, y: Double): Boolean {
        val element = element ?: return false
        return Tapestry.enabled && element.present && !element.hidden && !element.inactive &&
            x >= element.renderX && x < element.renderX + element.drawnWidth && y >= element.renderY && y < element.renderY + element.drawnHeight
    }

    fun save() = listOfNotNull(element).save()

    fun clear() {
        element?.remove()
        element = null
    }
}
