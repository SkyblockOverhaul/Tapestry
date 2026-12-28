package net.sbo.tapestry.mixin.chat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.FormattedCharSequence;
import net.sbo.tapestry.vanilla.chat.input.ChatInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Minecraft ties the suggestions of a command to the end of the screen. They have to follow a chat input the user moved. */
@Mixin(CommandSuggestions.class)
abstract class CommandSuggestionsMixin {
    @Shadow @Final private EditBox input;
    @Shadow @Final private int suggestionLineLimit;
    @Shadow @Final private List<FormattedCharSequence> commandUsage;

    @ModifyArg(
        method = "showSuggestions", index = 2, require = 0,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/CommandSuggestions$SuggestionsList;<init>(Lnet/minecraft/client/gui/components/CommandSuggestions;IIILjava/util/List;Z)V")
    )
    private int tapestry$listPlace(CommandSuggestions owner, int x, int y, int width, List<?> list, boolean narrated) {
        return ChatInput.listBase(this.input, y, Math.min(list.size(), this.suggestionLineLimit));
    }

    @ModifyExpressionValue(
        method = "extractUsage", require = 0,
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/screens/Screen;height:I")
    )
    private int tapestry$usagePlace(int height) {
        return ChatInput.usageBase(this.input, height, this.commandUsage.size());
    }
}
