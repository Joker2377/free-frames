package dev.loadweave.optimize;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.loadweave.Feature;
import dev.loadweave.SidebarText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class SidebarHudMixin {
    @Unique private SidebarText loadweave$text;

    @WrapMethod(method = "displayScoreboardSidebar")
    private void loadweave$sidebar(GuiGraphicsExtractor graphics, Objective objective, Operation<Void> original) {
        if (!Feature.SIDEBAR.active()) {
            original.call(graphics, objective);
            return;
        }
        if (this.loadweave$text == null) this.loadweave$text = new SidebarText();
        this.loadweave$text.begin();
        var target = (SidebarText.Target)(Object)graphics;
        var previous = target.loadweave$sidebar(this.loadweave$text);
        try {
            original.call(graphics, objective);
        } finally {
            target.loadweave$sidebar(previous);
        }
    }

    @WrapOperation(method = {"displayScoreboardSidebar", "lambda$displayScoreboardSidebar$1"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/network/chat/FormattedText;)I"))
    private int loadweave$width(Font font, FormattedText text, Operation<Integer> original) {
        return loadweave$text == null ? original.call(font, text) : loadweave$text.width(font, text, original);
    }

    @Inject(method = "onDisconnected", at = @At("HEAD"))
    private void loadweave$clear(CallbackInfo ci) {
        this.loadweave$text = null;
    }
}
