package net.sbo.tapestry.mixin.chat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.sbo.tapestry.api.hud.HudContext;
import net.sbo.tapestry.api.editor.HudEditorScreen;
import net.sbo.tapestry.api.Tapestry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Use the focused line count for preview and collision bounds without taking keyboard focus. */
@Mixin(ChatComponent.class)
abstract class ChatPreviewMixin {
    @ModifyExpressionValue(
        method = "getHeight()I",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;isChatFocused()Z")
    )
    private boolean tapestry$previewHeight(boolean focused) {
        return focused || (Tapestry.INSTANCE.getEnabled()
            && Minecraft.getInstance().gui.screen() instanceof HudEditorScreen editor
            && editor.getContext() == HudContext.CHAT);
    }
}
