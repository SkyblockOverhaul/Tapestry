package net.sbo.tapestry.mixin.hud;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.sbo.tapestry.keys.HudKeys;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
abstract class KeyMappingMixin {
    @Inject(method = "set", at = @At("TAIL"))
    private static void tapestry$input(InputConstants.Key key, boolean down, CallbackInfo ci) {
        HudKeys.input(key, down);
    }

    @Inject(method = "releaseAll", at = @At("TAIL"))
    private static void tapestry$release(CallbackInfo ci) {
        HudKeys.release();
    }

    @Inject(method = "setAll", at = @At("TAIL"))
    private static void tapestry$restore(CallbackInfo ci) {
        HudKeys.restore();
    }
}
