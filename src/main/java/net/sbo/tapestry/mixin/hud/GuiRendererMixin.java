package net.sbo.tapestry.mixin.hud;

import net.minecraft.client.gui.render.GuiRenderer;
import net.sbo.tapestry.element.effect.WorldBlur;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The world is done here and the GUI did not start yet. */
@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
    @Inject(method = "render()V", at = @At("HEAD"))
    private void tapestry$blur(CallbackInfo ci) {
        WorldBlur.render();
    }
}
