package dev.freeframes.bench.mixin;

import dev.freeframes.bench.Benchmark;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class Frame {
    @Inject(method = "runTick", at = @At("RETURN"))
    private void bench$end(boolean advance, CallbackInfo ci) {
        try {
            Benchmark.frame((Minecraft)(Object)this);
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
    }
}
