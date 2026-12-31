package dev.freeframes.transit.mixin;

import dev.freeframes.transit.Transit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "dev.freeframes.loading.Sections", remap = false)
abstract class LateTerrain {
    @Inject(method = "built", at = @At("HEAD"), cancellable = true)
    private static void transit$wait(CallbackInfoReturnable<Boolean> cir) {
        if (Transit.terrainLate) cir.setReturnValue(false);
    }
}
