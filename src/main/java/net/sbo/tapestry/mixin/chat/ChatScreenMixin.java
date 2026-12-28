package net.sbo.tapestry.mixin.chat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.sbo.tapestry.api.hud.ChatTransform;
import net.sbo.tapestry.vanilla.chat.ChatLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The chat screen draws focused messages itself. Only message clicks use the inverse transform. */
@Mixin(ChatScreen.class)
abstract class ChatScreenMixin {
    @WrapOperation(
        method = "extractRenderState",
    //#if MC >= 26.4
    //$$     at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V")
    //$$ )
    //$$ private void tapestry$focusedChat(ChatComponent chat, GuiGraphicsExtractor ctx, Font font, int ticks,
    //$$                                   ChatComponent.DisplayMode mode, boolean insertions, Operation<Void> original) {
    //#else
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V")
    )
    private void tapestry$focusedChat(ChatComponent chat, GuiGraphicsExtractor ctx, Font font, int ticks,
                                      int mouseX, int mouseY, ChatComponent.DisplayMode mode, boolean insertions,
                                      Operation<Void> original) {
    //#endif
        final int state = ChatTransform.begin(ctx);
        if (state == ChatTransform.HIDDEN) return;
        try {
            //#if MC >= 26.4
            //$$ original.call(chat, ctx, font, ticks, mode, insertions);
            //#else
            original.call(chat, ctx, font, ticks, mouseX, mouseY, mode, insertions);
            //#endif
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
