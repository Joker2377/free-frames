package dev.freeframes.check.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.freeframes.check.PackCheck;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingOverlay.class)
abstract class OverlayProbe {
    @Inject(method = "extractRenderState", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/screens/LoadingOverlay;extractProgressBar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIF)V"))
    private void test$fullScreen(CallbackInfo ci) {
        PackCheck.fullscreen++;
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/packs/resources/ReloadInstance;checkExceptions()V"))
    private void test$recovery(ReloadInstance reload, Operation<Void> original) {
        original.call(reload);
        PackCheck.completed++;
        if (PackCheck.failOnce) {
            PackCheck.failOnce = false;
            throw new IllegalStateException("FREEFRAMES_INTENTIONAL_TEST_FAILURE");
        }
    }
}
