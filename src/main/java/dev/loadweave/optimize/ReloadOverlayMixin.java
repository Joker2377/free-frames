package dev.loadweave.optimize;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.loadweave.Feature;
import dev.loadweave.Settings;
import dev.loadweave.loading.LoadingPages;
import dev.loadweave.loading.ScreenDraw;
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

    @Unique private boolean loadweave$background;
    @Unique private boolean loadweave$shorten;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void loadweave$choosePresentation(CallbackInfo ci) {
        loadweave$background = fadeIn && Feature.BACKGROUND.active() && minecraft.isGameLoadFinished();
        loadweave$shorten = loadweave$background
            || Feature.SMOOTH.active() && (!fadeIn || Settings.SYSTEM.unavailable(Feature.BACKGROUND) == null);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void loadweave$drawBehind(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
        if (!loadweave$background) return;
        var screen = minecraft.gui.screen();
        if (screen != null) ScreenDraw.screen(minecraft, screen, graphics);
        else if (minecraft.level == null) return;
        ci.cancel();
    }

    @Inject(method = "extractProgressBar", at = @At("HEAD"), cancellable = true)
    private void loadweave$ownBar(CallbackInfo ci) {
        if (LoadingPages.unified()) ci.cancel();
    }

    @ModifyReturnValue(method = "isReadyToFadeOut", at = @At("RETURN"))
    private boolean loadweave$allowCompletion(boolean ready) {
        return loadweave$shorten || ready;
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void loadweave$releaseCompleted(CallbackInfo ci) {
        if (loadweave$shorten && fadeOutStart >= 0 && minecraft.gui.overlay() == (Object) this) {
            minecraft.gui.setOverlay(null);
        }
    }
}
