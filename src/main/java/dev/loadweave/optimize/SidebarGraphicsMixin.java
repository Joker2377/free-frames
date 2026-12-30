package dev.loadweave.optimize;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.loadweave.SidebarText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GuiGraphicsExtractor.class)
abstract class SidebarGraphicsMixin implements SidebarText.Target {
    @Unique private SidebarText loadweave$active;

    @Override
    public SidebarText loadweave$sidebar(SidebarText cache) {
        SidebarText previous = this.loadweave$active;
        this.loadweave$active = cache;
        return previous;
    }

    @WrapOperation(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;getVisualOrderText()Lnet/minecraft/util/FormattedCharSequence;"))
    private FormattedCharSequence loadweave$ordered(Component text, Operation<FormattedCharSequence> original) {
        return this.loadweave$active == null ? original.call(text) : this.loadweave$active.resolve(text, original);
    }
}
