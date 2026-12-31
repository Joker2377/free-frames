package dev.freeframes.transit.mixin;

import dev.freeframes.transit.Transit;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class FrameMixin {
    @Inject(method = "runTick", at = @At("RETURN"))
    private void test$afterFrame(boolean advanceGameTime, CallbackInfo ci) {
        try {
            Transit.afterFrame((Minecraft)(Object)this);
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
    }
}
