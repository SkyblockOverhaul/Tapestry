package net.sbo.tapestry.mixin.packet;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.sbo.tapestry.vanilla.server.ServerPing;
import net.sbo.tapestry.vanilla.server.ServerTps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ServerStatsMixin {
    @Inject(method = "handlePongResponse", at = @At("HEAD"))
    private void tapestry$pong(ClientboundPongResponsePacket packet, CallbackInfo ci) {
        ServerPing.receive(packet.time());
    }

    @Inject(method = "handleSetTime", at = @At("HEAD"))
    private void tapestry$time(ClientboundSetTimePacket packet, CallbackInfo ci) {
        ServerTps.receive(packet.gameTime());
    }

    @Inject(method = {"handleLogin", "handleRespawn"}, at = @At("HEAD"))
    private void tapestry$newWorld(CallbackInfo ci) {
        ServerTps.reset();
        ServerPing.serverChanged();
    }
}
