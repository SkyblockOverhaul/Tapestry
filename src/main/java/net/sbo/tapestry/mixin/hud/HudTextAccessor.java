package net.sbo.tapestry.mixin.hud;

import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The state behind the held item name and the action bar, read only. */
@Mixin(Hud.class)
public interface HudTextAccessor {
    @Accessor("overlayMessageString")
    Component tapestry$actionBar();

    @Accessor("overlayMessageTime")
    int tapestry$actionBarTime();

    @Accessor("lastToolHighlight")
    ItemStack tapestry$heldItem();

    @Accessor("toolHighlightTimer")
    int tapestry$heldItemTime();
}
