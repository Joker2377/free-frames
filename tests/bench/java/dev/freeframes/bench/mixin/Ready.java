package dev.freeframes.bench.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.freeframes.bench.Benchmark;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LoadingOverlay.class)
abstract class Ready {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/packs/resources/ReloadInstance;isDone()Z"))
    private boolean bench$observe(boolean done) {
        if (done) Benchmark.ready();
        return done;
    }
}
