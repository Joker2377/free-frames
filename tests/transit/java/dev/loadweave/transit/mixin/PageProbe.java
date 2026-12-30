package dev.loadweave.transit.mixin;

import dev.loadweave.transit.Transit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "dev.loadweave.loading.LoadingPages", remap = false)
abstract class PageProbe {
    @Inject(method = "change", at = @At("HEAD"))
    private static void transit$changed(CallbackInfo ci) {
        Transit.pageChanges++;
    }
}
