package net.sbo.tapestry.mixin.hud;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.minecraft.client.gui.font.FontManager$CachedFontProvider")
public interface CachedFontAccessor {
    @Invoker("invalidate")
    void tapestry$invalidate();
}
