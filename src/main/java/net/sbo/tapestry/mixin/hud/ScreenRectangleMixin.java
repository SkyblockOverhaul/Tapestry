package net.sbo.tapestry.mixin.hud;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.sbo.tapestry.api.Tapestry;
import org.joml.Matrix3x2fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Minecraft rounds a moved rectangle to whole GUI pixels. The editor needs the exact edges to center an element. */
@Mixin(ScreenRectangle.class)
abstract class ScreenRectangleMixin {
    @Inject(method = "transformMaxBounds", at = @At("HEAD"), require = 0)
    private void tapestry$exact(Matrix3x2fc pose, CallbackInfoReturnable<ScreenRectangle> cir) {
        Tapestry.recordExact((ScreenRectangle) (Object) this, pose);
    }
}
