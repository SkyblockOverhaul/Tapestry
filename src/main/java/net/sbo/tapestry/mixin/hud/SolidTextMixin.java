package net.sbo.tapestry.mixin.hud;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.sbo.tapestry.library.font.GameFont;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Minecraft draws opaque text before the box behind it, which fits letters without smooth edges. The ones of an own font have to come after
 * the box. require = 0: 26.2 always draws them in that order.
 */
@Mixin(SubmitNodeCollection.class)
abstract class SolidTextMixin {
    @ModifyReturnValue(method = "canRenderAsSolid", at = @At("RETURN"), require = 0)
    private static boolean tapestry$solid(boolean original) {
        return original && !GameFont.getReplaced();
    }
}
