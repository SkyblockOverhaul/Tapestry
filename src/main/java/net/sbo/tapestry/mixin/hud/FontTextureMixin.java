package net.sbo.tapestry.mixin.hud;

//#if MC > 26.2
//$$ import com.mojang.renderpearl.api.textures.FilterMode;
//#else
import com.mojang.blaze3d.textures.FilterMode;
//#endif
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.font.FontTexture;
import net.sbo.tapestry.library.font.GameGlyphs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Only text in the world reads the filter of the atlas. The GUI always draws without one. Letters and the box behind them have to share one
 * texture, else Minecraft draws the box last and their smooth edges cut holes into it. So the atlas for the world is larger.
 * ImmediatelyFast changes the same numbers. Both have to work in any order, so this never replaces a constant and require is 0.
 */
@Mixin(FontTexture.class)
abstract class FontTextureMixin {
    @Unique
    private int tapestry$size;

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/SamplerCache;getRepeat"), require = 0)
    private FilterMode tapestry$smooth(FilterMode mode) {
        return GameGlyphs.getSmoothAtlas() ? FilterMode.LINEAR : mode;
    }

    @ModifyExpressionValue(method = "<init>", at = @At(value = "CONSTANT", args = "intValue=256"), require = 0)
    private int tapestry$size(int size) {
        tapestry$size = GameGlyphs.getSmoothAtlas() ? Math.max(size, GameGlyphs.WORLD_ATLAS) : size;
        return tapestry$size;
    }

    @ModifyExpressionValue(method = "add", at = @At(value = "CONSTANT", args = "floatValue=256"), require = 0)
    private float tapestry$scale(float size) {
        return tapestry$size == 0 ? size : tapestry$size;
    }
}
