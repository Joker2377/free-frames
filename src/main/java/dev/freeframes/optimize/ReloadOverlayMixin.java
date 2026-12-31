package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.freeframes.Feature;
import dev.freeframes.Settings;
import dev.freeframes.loading.LoadingPages;
import dev.freeframes.loading.ScreenDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingOverlay.class)
abstract class ReloadOverlayMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private boolean fadeIn;
    @Shadow private long fadeOutStart;

    @Unique private boolean freeframes$background;
    @Unique private boolean freeframes$shorten;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void freeframes$choosePresentation(CallbackInfo ci) {
        freeframes$background = fadeIn && Feature.BACKGROUND.active() && minecraft.isGameLoadFinished();
        freeframes$shorten = freeframes$background
            || Feature.SMOOTH.active() && (!fadeIn || !Feature.BACKGROUND.yields());
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void freeframes$drawBehind(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
        if (!freeframes$background) return;
        var screen = minecraft.gui.screen();
        if (screen != null) ScreenDraw.screen(minecraft, screen, graphics);
        else if (minecraft.level == null) return;
        ci.cancel();
    }

    @Inject(method = "extractProgressBar", at = @At("HEAD"), cancellable = true)
    private void freeframes$ownBar(CallbackInfo ci) {
        if (LoadingPages.unified()) ci.cancel();
    }

    @ModifyReturnValue(method = "isReadyToFadeOut", at = @At("RETURN"))
    private boolean freeframes$allowCompletion(boolean ready) {
        return freeframes$shorten || ready;
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void freeframes$releaseCompleted(CallbackInfo ci) {
        if (freeframes$shorten && fadeOutStart >= 0 && minecraft.gui.overlay() == (Object) this) {
            minecraft.gui.setOverlay(null);
        }
    }
}
