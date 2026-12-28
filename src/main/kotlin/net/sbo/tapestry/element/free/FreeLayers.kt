package net.sbo.tapestry.element.free

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier
import net.sbo.tapestry.api.Tapestry
import net.sbo.tapestry.api.editor.EditorSettings
import net.sbo.tapestry.api.editor.EditorTarget
import net.sbo.tapestry.api.hud.HudContext
import net.sbo.tapestry.element.HudOrder
import net.sbo.tapestry.element.layered
import net.sbo.tapestry.element.save
import net.sbo.tapestry.vanilla.VanillaHud
import net.sbo.tapestry.vanilla.hudElement

/** Every kind of [FreeElements] with its place in the HUD. Frames lie behind all other elements, texts in front of them. */
internal object FreeLayers {
    val kinds: List<FreeElements> = listOf(CustomFrames, CustomTexts)

    fun install() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Identifier.parse("tapestry:frames"), hudElement { ctx, _ -> draw(ctx, CustomFrames) })
        HudElementRegistry.addLast(Identifier.parse("tapestry:texts"), hudElement { ctx, _ -> if (!HudOrder.drawn) drawTexts(ctx) })
    }

    fun drawTexts(ctx: GuiGraphicsExtractor) = draw(ctx, CustomTexts)

    fun layered() = CustomFrames.elements.layered() || CustomTexts.elements.layered()

    private fun draw(ctx: GuiGraphicsExtractor, kind: FreeElements) {
        if (kind.elements.isEmpty() || !Tapestry.enabled || !VanillaHud.inUse()) return
        val mc = Minecraft.getInstance()
        kind.draw(ctx, HudContext.of(mc.gui.screen()), mc.window.guiScaledWidth, mc.window.guiScaledHeight)
    }

    fun kindOf(target: EditorTarget): FreeElements? = kinds.firstOrNull { it.owns(target) }

    fun configure(settings: EditorSettings) = kinds.forEach { it.configure(settings) }

    fun save() = kinds.forEach { it.elements.save() }

    fun clear() = kinds.forEach { it.clear() }
}
