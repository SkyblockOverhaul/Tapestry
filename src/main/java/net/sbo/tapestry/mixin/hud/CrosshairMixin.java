package net.sbo.tapestry.mixin.hud;

//#if MC >= 26.4
//$$ import net.minecraft.client.gui.GuiPipeline;
//#elseif MC > 26.2
//$$ import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//#else
import com.mojang.blaze3d.pipeline.RenderPipeline;
//#endif
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.sbo.tapestry.vanilla.Crosshair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Swaps only the crosshair sprite. The vanilla checks before it and the attack indicator after it stay untouched. */
@Mixin(Hud.class)
abstract class CrosshairMixin {
    @WrapOperation(
        method = "extractCrosshair",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite", ordinal = 0)
    )
    private void tapestry$crosshair(
        //#if MC >= 26.4
        //$$ GuiGraphicsExtractor ctx, GuiPipeline pipeline, Identifier sprite, int x, int y, int width, int height, Operation<Void> original
        //#else
        GuiGraphicsExtractor ctx, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, Operation<Void> original
        //#endif
    ) {
        if (!Crosshair.draw(ctx)) original.call(ctx, pipeline, sprite, x, y, width, height);
    }
}
