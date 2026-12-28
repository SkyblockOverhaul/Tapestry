package net.sbo.tapestry.mixin.packet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.sbo.tapestry.skyblock.SkyBlockHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Other mods remove or change the action bar later on. The packet still has everything. Its handler first runs on the network thread too. */
@Mixin(ClientPacketListener.class)
abstract class StatPacketMixin {
    @Inject(method = "handleSystemChat", at = @At("HEAD"))
    private void tapestry$actionBar(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        if (packet.overlay() && Minecraft.getInstance().isSameThread()) SkyBlockHud.receive(packet.content());
    }

    @Inject(method = "setActionBarText", at = @At("HEAD"))
    private void tapestry$actionBarText(ClientboundSetActionBarTextPacket packet, CallbackInfo ci) {
        if (Minecraft.getInstance().isSameThread()) SkyBlockHud.receive(packet.text());
    }
}
