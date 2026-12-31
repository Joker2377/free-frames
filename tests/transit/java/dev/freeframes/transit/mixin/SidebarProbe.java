package dev.freeframes.transit.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.freeframes.SidebarText;
import dev.freeframes.transit.Transit;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SidebarText.class, remap = false)
abstract class SidebarProbe {
    @Inject(method = "width", at = @At("RETURN"))
    private void test$measure(Font font, FormattedText text, Operation<Integer> op, CallbackInfoReturnable<Integer> cir) {
        if (font.width(text) != cir.getReturnValue()) throw new AssertionError("stale sidebar width");
        Transit.widths++;
    }

    @Inject(method = "resolve", at = @At("RETURN"))
    private void test$compare(Component component, Operation<FormattedCharSequence> op,
            CallbackInfoReturnable<FormattedCharSequence> cir) {
        Transit.line(component, cir.getReturnValue());
    }
}
