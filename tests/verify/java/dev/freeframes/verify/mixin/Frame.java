package dev.freeframes.verify.mixin;

import dev.freeframes.verify.Check;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class Frame {
    @Inject(method = "runTick", at = @At("RETURN"))
    private void verify$frame(boolean advance, CallbackInfo ci) {
        try {
            Check.frame((Minecraft)(Object)this);
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }
}
