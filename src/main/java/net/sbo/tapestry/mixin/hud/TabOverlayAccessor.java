package net.sbo.tapestry.mixin.hud;

import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** The sorted entries and both server texts of the vanilla player list, so the custom one shows exactly the same data. */
@Mixin(PlayerTabOverlay.class)
public interface TabOverlayAccessor {
    @Accessor("header")
    Component tapestry$header();

    @Accessor("footer")
    Component tapestry$footer();

    @Invoker("getPlayerInfos")
    List<PlayerInfo> tapestry$players();
}
