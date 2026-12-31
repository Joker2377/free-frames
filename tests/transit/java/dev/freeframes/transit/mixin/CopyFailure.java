package dev.freeframes.transit.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "dev.freeframes.loading.ColorTarget", remap = false)
abstract class CopyFailure {
    @Inject(method = "copy", at = @At("HEAD"))
    private static void transit$refuse(RenderTarget source, CallbackInfoReturnable<RenderTarget> cir) {
        if (Boolean.getBoolean("freeframes.test.refuseCopies")) throw new IllegalStateException("copy refused by the test");
    }
}
