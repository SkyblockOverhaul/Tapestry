package net.sbo.tapestry.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.sbo.tapestry.api.ChatTransform;
import net.sbo.tapestry.vanilla.chat.ChatLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The chat screen draws focused messages itself. Only message clicks use the inverse transform. */
@Mixin(ChatScreen.class)
abstract class ChatScreenMixin {
    @Redirect(
        method = "extractRenderState",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V")
    )
    private void tapestry$focusedChat(ChatComponent chat, GuiGraphicsExtractor ctx, Font font, int ticks,
                                      int mouseX, int mouseY, ChatComponent.DisplayMode mode, boolean insertions) {
        final int state = ChatTransform.begin(ctx);
        if (state == ChatTransform.HIDDEN) return;
        try {
            chat.extractRenderState(ctx, font, ticks, mouseX, mouseY, mode, insertions);
        } finally {
            if (state == ChatTransform.PUSHED) ctx.pose().popMatrix();
        }
    }

    @WrapOperation(
        method = "extractRenderState",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"),
        require = 0
    )
    private void tapestry$inputBar(GuiGraphicsExtractor ctx, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
        if (!ChatLook.bar(ctx, x0, y0, x1, y1)) original.call(ctx, x0, y0, x1, y1, color);
    }

    @ModifyArg(method = "mouseClicked", index = 1,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/ActiveTextCollector$ClickableStyleFinder;<init>(Lnet/minecraft/client/gui/Font;II)V"))
    private int tapestry$clickX(int x) {
        return ChatTransform.clickX(x);
    }

    @ModifyArg(method = "mouseClicked", index = 2,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/ActiveTextCollector$ClickableStyleFinder;<init>(Lnet/minecraft/client/gui/Font;II)V"))
    private int tapestry$clickY(int y) {
        return ChatTransform.clickY(y);
    }
}
