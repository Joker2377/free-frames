package clicktest.mixin;

import clicktest.Clicks;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MouseHandler.class, priority = 100)
abstract class Button {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void clicks$arrived(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (button.button() == 0 && action == 1) Clicks.arrived.incrementAndGet();
    }

    @Inject(method = "onButton", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/KeyMapping;click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V"))
    private void clicks$counted(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (button.button() == 0) Clicks.counted.incrementAndGet();
    }
}
