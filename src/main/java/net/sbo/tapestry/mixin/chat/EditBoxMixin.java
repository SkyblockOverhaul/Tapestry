package net.sbo.tapestry.mixin.chat;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.sbo.tapestry.vanilla.chat.input.ChatInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets the chat input draw and measure its text in another font. Every other input box only pays one comparison.
 * Typing, selecting, history and suggestions stay vanilla, they just ask for other text widths.
 */
@Mixin(EditBox.class)
abstract class EditBoxMixin {
    @Unique
    private EditBox tapestry$self() {
        return (EditBox) (Object) this;
    }

    @WrapMethod(method = "extractWidgetRenderState", require = 0)
    //#if MC >= 26.4
    //$$ private void tapestry$draw(GuiGraphicsExtractor ctx, Operation<Void> original) {
    //$$     if (!ChatInput.owns(tapestry$self())) {
    //$$         original.call(ctx);
    //$$         return;
    //$$     }
    //$$     ctx.pose().pushMatrix();
    //$$     ctx.pose().translate(0f, ChatInput.AWAY);
    //$$     try {
    //$$         original.call(ctx);
    //$$     } finally {
    //$$         ctx.pose().popMatrix();
    //$$     }
    //$$     ChatInput.draw(tapestry$self(), ctx);
    //$$ }
    //#else
    private void tapestry$draw(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta, Operation<Void> original) {
        if (!ChatInput.owns(tapestry$self())) {
            original.call(ctx, mouseX, mouseY, delta);
            return;
        }
        ctx.pose().pushMatrix();
        ctx.pose().translate(0f, ChatInput.AWAY);
        try {
            original.call(ctx, mouseX, mouseY, delta);
        } finally {
            ctx.pose().popMatrix();
        }
        ChatInput.draw(tapestry$self(), ctx);
    }
    //#endif

    @WrapOperation(
        method = {"extractWidgetRenderState", "findClickedPositionInText", "scrollTo"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;plainSubstrByWidth(Ljava/lang/String;I)Ljava/lang/String;"),
        require = 0
    )
    private String tapestry$fit(Font font, String text, int width, Operation<String> original) {
        return ChatInput.owns(tapestry$self()) ? ChatInput.fit(text, width, false) : original.call(font, text, width);
    }

    @WrapOperation(
        method = "scrollTo",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;plainSubstrByWidth(Ljava/lang/String;IZ)Ljava/lang/String;"),
        require = 0
    )
    private String tapestry$fitEnd(Font font, String text, int width, boolean end, Operation<String> original) {
        return ChatInput.owns(tapestry$self()) ? ChatInput.fit(text, width, end) : original.call(font, text, width, end);
    }

    @WrapOperation(
        method = "getScreenX",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;width(Ljava/lang/String;)I"),
        require = 0
    )
    private int tapestry$width(Font font, String text, Operation<Integer> original) {
        return ChatInput.owns(tapestry$self()) ? ChatInput.width(text) : original.call(font, text);
    }
}
