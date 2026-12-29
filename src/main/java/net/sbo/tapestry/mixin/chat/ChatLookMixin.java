package net.sbo.tapestry.mixin.chat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.FormattedCharSequence;
import net.sbo.tapestry.vanilla.chat.ChatHistory;
import net.sbo.tapestry.vanilla.chat.ChatLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Swaps only the sink the chat draws its lines into. Messages, wrapping, scrolling, fading and every method stay vanilla,
 * and the original call always runs, so chat listeners and other chat mods see no difference.
 * Without a custom look the original sink passes through. require = 0: a mod that rebuilds this method keeps its own chat look.
 */
@Mixin(ChatComponent.class)
abstract class ChatLookMixin {
    private static final String PASS =
        "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V";

    /** The same object back means there is no custom look. */
    @SuppressWarnings("ReferenceEquality")
    @WrapOperation(
        //#if MC >= 26.4
        //$$ method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
        //#else
        method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
        //#endif
        at = @At(value = "INVOKE", target = PASS),
        require = 0
    )
    private void tapestry$look(
        ChatComponent chat, ChatComponent.ChatGraphicsAccess access, int height, int ticks, ChatComponent.DisplayMode mode,
        Operation<Void> original, @Local(argsOnly = true) GuiGraphicsExtractor ctx
    ) {
        final ChatComponent.ChatGraphicsAccess look = ChatLook.begin(ctx, access);
        try {
            original.call(chat, look, height, ticks, mode);
        } finally {
            if (look != access) ChatLook.finish(ctx, ticks);
        }
    }

    /** The length of the history and of its wrapped lines. Other mods may raise the same number, the highest one wins. */
    @ModifyExpressionValue(method = {"addMessageToDisplayQueue", "addMessageToQueue"}, at = @At(value = "CONSTANT", args = "intValue=100"), require = 0)
    private int tapestry$limit(int original) {
        return ChatLook.limit(original);
    }

    @ModifyReturnValue(method = "getWidth()I", at = @At("RETURN"), require = 0)
    private int tapestry$width(int original) {
        return ChatLook.width(original);
    }

    @ModifyExpressionValue(method = "addMessageToDisplayQueue", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/chat/GuiMessage;splitLines(Lnet/minecraft/client/gui/Font;I)Ljava/util/List;"), require = 0)
    private List<FormattedCharSequence> tapestry$wrap(List<FormattedCharSequence> lines) {
        return ChatLook.wrapped(lines);
    }

    /** A message on its way to the display lines, after it went into the log and before it is wrapped. The history stays complete. */
    @WrapMethod(method = "addMessageToDisplayQueue", require = 0)
    private void tapestry$display(GuiMessage message, Operation<Void> original) {
        final GuiMessage shown = ChatHistory.display((ChatComponent) (Object) this, message);
        if (shown != null) original.call(shown);
        ChatHistory.settle((ChatComponent) (Object) this);
    }

    @WrapOperation(method = "captureClickableText", at = @At(value = "INVOKE", target = PASS), require = 0)
    private void tapestry$clicks(
        ChatComponent chat, ChatComponent.ChatGraphicsAccess access, int height, int ticks, ChatComponent.DisplayMode mode, Operation<Void> original
    ) {
        original.call(chat, ChatLook.clicks(access), height, ticks, mode);
    }
}
