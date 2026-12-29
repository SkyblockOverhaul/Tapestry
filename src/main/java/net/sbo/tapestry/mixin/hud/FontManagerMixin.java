package net.sbo.tapestry.mixin.hud;

import com.mojang.blaze3d.font.GlyphProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.gui.font.FontOption;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.Identifier;
import net.sbo.tapestry.library.font.GameFont;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FontManager.class)
abstract class FontManagerMixin {
    @Shadow
    private static Set<FontOption> getFontOptions(Options options) {
        throw new AssertionError();
    }

    @Inject(method = "apply", at = @At("HEAD"))
    private void tapestry$detach(CallbackInfo ci) {
        GameFont.detach();
    }

    /** Keep the original providers in pack order for every character the chosen font leaves to Minecraft. */
    @Inject(method = "createFontSet", at = @At("RETURN"))
    private void tapestry$font(Identifier id, List<GlyphProvider.Conditional> providers, Set<FontOption> options,
                                      CallbackInfoReturnable<FontSet> cir) {
        boolean mod = !Minecraft.DEFAULT_FONT.equals(id);
        if (mod && (id.getNamespace().equals("minecraft") || !FabricLoader.getInstance().isModLoaded(id.getNamespace()))) return;
        FontSet font = cir.getReturnValue();
        GameFont.attach(mod ? id.getPath() : null, providers, provider -> {
            List<GlyphProvider.Conditional> next = providers;
            if (provider != null) {
                next = new ArrayList<>(providers.size() + 1);
                next.add(new GlyphProvider.Conditional(provider, FontOption.Filter.ALWAYS_PASS));
                next.addAll(providers);
            }
            font.reload(next, getFontOptions(Minecraft.getInstance().options));
        });
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void tapestry$close(CallbackInfo ci) {
        GameFont.close();
    }
}
