package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.freeframes.SidebarText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GuiGraphicsExtractor.class)
abstract class SidebarGraphicsMixin implements SidebarText.Target {
    @Unique private SidebarText freeframes$active;

    @Override
    public SidebarText freeframes$sidebar(SidebarText cache) {
        SidebarText previous = this.freeframes$active;
        this.freeframes$active = cache;
        return previous;
    }

    @WrapOperation(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;getVisualOrderText()Lnet/minecraft/util/FormattedCharSequence;"))
    private FormattedCharSequence freeframes$ordered(Component text, Operation<FormattedCharSequence> original) {
        return this.freeframes$active == null ? original.call(text) : this.freeframes$active.resolve(text, original);
    }
}
