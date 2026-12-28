package net.sbo.tapestry.mixin.screen;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.sbo.tapestry.api.editor.HudEditorScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Skip the effect cards only on the inventory drawn inside the HUD editor. */
@Mixin(InventoryScreen.class)
abstract class InventoryPreviewMixin {
    /** Only the very screen of the preview counts, so this compares the object. */
    @SuppressWarnings("ReferenceEquality")
    @WrapWithCondition(
    //#if MC >= 26.4
    //$$     method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
    //$$     at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/EffectsInInventory;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V")
    //$$ )
    //$$ private boolean tapestry$showEffects(EffectsInInventory effects, GuiGraphicsExtractor ctx) {
    //#else
        method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/EffectsInInventory;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V")
    )
    private boolean tapestry$showEffects(EffectsInInventory effects, GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
    //#endif
        return !(Minecraft.getInstance().gui.screen() instanceof HudEditorScreen editor)
            || editor.getInventoryPreview() != (Object) this;
    }
}
