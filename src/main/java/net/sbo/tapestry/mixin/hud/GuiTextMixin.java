package net.sbo.tapestry.mixin.hud;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import net.sbo.tapestry.library.font.GameFont;
import org.joml.Matrix3x2fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GuiTextRenderState.class)
abstract class GuiTextMixin {
    @Shadow
    @Final
    public Matrix3x2fc pose;

    @WrapOperation(method = "ensurePrepared", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"))
    private Font.PreparedText tapestry$aim(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty,
                                           int background, Operation<Font.PreparedText> original) {
        GameFont.aimAtGui(pose);
        try {
            return original.call(font, text, x, y, color, shadow, empty, background);
        } finally {
            GameFont.aimAtWorld();
        }
    }
}
