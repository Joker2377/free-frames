package dev.freeframes.transit.mixin;

import dev.freeframes.transit.Transit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "dev.freeframes.loading.HeldFrame", remap = false)
abstract class CopyProbe {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void transit$made(CallbackInfo ci) {
        Transit.copied(1);
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void transit$closed(CallbackInfo ci) {
        Transit.copied(-1);
    }
}
