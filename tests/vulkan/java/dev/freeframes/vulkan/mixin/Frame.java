package dev.freeframes.vulkan.mixin;

import dev.freeframes.vulkan.Reloads;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class Frame {
    @Inject(method = "run", at = @At("HEAD"))
    private void test$stall(CallbackInfo ci) throws InterruptedException {
        Thread.sleep(5000);
    }

    @Inject(method = "runTick", at = @At("RETURN"))
    private void test$frame(boolean advanceGameTime, CallbackInfo ci) {
        try {
            Reloads.frame((Minecraft)(Object)this);
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
    }
}
