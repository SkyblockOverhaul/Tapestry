package net.sbo.tapestry.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.sbo.tapestry.skyblock.SkyBlockHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the original message in Minecraft so disabling the replacement takes effect immediately. */
@Mixin(Hud.class)
abstract class ActionBarMixin {
    @Inject(method = "setOverlayMessage", at = @At("TAIL"))
    private void tapestry$receive(Component message, boolean animate, CallbackInfo ci) {
        SkyBlockHud.receive(message);
    }

    @ModifyExpressionValue(
        method = "extractOverlayMessage",
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Hud;overlayMessageString:Lnet/minecraft/network/chat/Component;")
    )
    private Component tapestry$remainingText(Component original) {
        return SkyBlockHud.remainingText(original);
    }
}
