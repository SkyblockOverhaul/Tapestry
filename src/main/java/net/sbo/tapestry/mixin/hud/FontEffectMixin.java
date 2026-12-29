package net.sbo.tapestry.mixin.hud;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.sbo.tapestry.library.font.GameFont;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The box behind text and its lines. */
@Mixin(targets = "net.minecraft.client.gui.font.FontManager$CachedFontProvider")
abstract class FontEffectMixin {
    @ModifyReturnValue(method = "effect", at = @At("RETURN"))
    private EffectGlyph tapestry$effect(EffectGlyph original) {
        return GameFont.effect(original);
    }
}
