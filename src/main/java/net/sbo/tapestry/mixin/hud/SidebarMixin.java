package net.sbo.tapestry.mixin.hud;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.sbo.tapestry.skyblock.SkyBlockHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class SidebarMixin {
    @Inject(method = {"handlePlayerInfoUpdate", "handlePlayerInfoRemove"}, at = @At("TAIL"))
    private void tapestry$invalidateTab(CallbackInfo ci) {
        SkyBlockHud.invalidateTab();
    }

    @Inject(method = {
        "handleSetPlayerTeamPacket", "handleSetScore", "handleResetScore",
        "handleAddObjective", "handleSetDisplayObjective"
    }, at = @At("TAIL"))
    private void tapestry$invalidateSidebar(CallbackInfo ci) {
        SkyBlockHud.invalidateSidebar();
    }
}
