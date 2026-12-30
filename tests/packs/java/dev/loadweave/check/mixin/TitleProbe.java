package dev.loadweave.check.mixin;

import dev.loadweave.check.PackCheck;
import dev.loadweave.optimize.GuiOverlayAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
abstract class TitleProbe {
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void test$activeMenu(CallbackInfo ci) {
        if (((GuiOverlayAccess)Minecraft.getInstance().gui).loadweave$actualOverlay() != null) {
            PackCheck.titleFrames++;
        }
    }
}
