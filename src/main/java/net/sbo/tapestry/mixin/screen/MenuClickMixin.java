package net.sbo.tapestry.mixin.screen;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.sbo.tapestry.skyblock.SkyBlockHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells which pet the player chose. The chat only has its name, and a player can own several with the same one. */
@Mixin(MultiPlayerGameMode.class)
abstract class MenuClickMixin {
    @Inject(method = "handleContainerInput", at = @At("HEAD"))
    private void tapestry$click(int menu, int slot, int button, ContainerInput input, Player player, CallbackInfo ci) {
        if (input == ContainerInput.PICKUP) SkyBlockHud.click(slot, button);
    }
}
