package dev.ctux.ynotfound.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ctux.ynotfound.ChatIcons;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)I"))
    private int ynotfound$drawIcons(GuiGraphics graphics, Font font, FormattedCharSequence line,
                                     int x, int y, int color, Operation<Integer> original) {
        int end = original.call(graphics, font, line, x, y, color);
        ChatIcons.draw(graphics, font, line, x, y);
        return end;
    }
}
