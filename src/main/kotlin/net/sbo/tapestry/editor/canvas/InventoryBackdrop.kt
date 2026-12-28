package net.sbo.tapestry.editor.canvas

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.sbo.tapestry.api.editor.HudEditorScreen

/** The player inventory behind the elements while the Inventory context is edited, so the user sees what they would cover. */
internal class InventoryBackdrop(private val screen: HudEditorScreen) {
    var preview: InventoryScreen? = null
        private set

    /** Draws the inventory. The preview never becomes the active screen and receives no inventory input. In creative mode nothing is drawn. */
    fun draw(ctx: GuiGraphicsExtractor) {
        val width = screen.width
        val height = screen.height
        val player = Minecraft.getInstance().player ?: return
        if (player.hasInfiniteMaterials()) return
        val inventory = preview ?: object : InventoryScreen(player) {
            override fun extractTransparentBackground(ctx: GuiGraphicsExtractor) = Unit
        }.also {
            it.init(width, height)
            preview = it
        }
        if (inventory.width != width || inventory.height != height) inventory.init(width, height)
        ctx.nextStratum()
        //#if MC >= 26.4
        //$$ ctx.extractWithoutMouse {
        //$$     inventory.extractBackground(ctx)
        //$$     inventory.extractRenderState(ctx)
        //$$ }
        //#else
        val delta = Minecraft.getInstance().deltaTracker.gameTimeDeltaTicks
        inventory.extractBackground(ctx, -1, -1, delta)
        inventory.extractRenderState(ctx, -1, -1, delta)
        //#endif
        ctx.nextStratum()
    }

    fun clear() {
        preview = null
    }
}
