package net.sbo.tapestry.mixin.hud;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.sbo.tapestry.api.Tapestry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observe the rectangle Minecraft already computed. No second bounds lookup or callback allocation. */
@Mixin(GuiRenderState.class)
abstract class GuiRenderStateMixin {
    @ModifyExpressionValue(
        method = "findAppropriateNode",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/state/gui/ScreenArea;bounds()Lnet/minecraft/client/gui/navigation/ScreenRectangle;")
    )
    private ScreenRectangle tapestry$bounds(ScreenRectangle bounds) {
        if (bounds != null) Tapestry.recordBounds(bounds);
        return bounds;
    }
}
