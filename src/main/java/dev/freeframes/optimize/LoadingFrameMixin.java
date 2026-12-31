package dev.freeframes.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import dev.freeframes.loading.LoadingPages;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class LoadingFrameMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void freeframes$beforeFrame(CallbackInfo ci) {
        LoadingPages.beforeFrame(minecraft);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void freeframes$afterFrame(CallbackInfo ci, @Local GuiGraphicsExtractor graphics) {
        LoadingPages.afterFrame(minecraft, graphics);
    }
}
