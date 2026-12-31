package dev.freeframes.vulkan.mixin;

import dev.freeframes.vulkan.Reloads;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.mojang.blaze3d.vulkan.VulkanCommandEncoder")
abstract class Encoder {
    @Inject(method = "createRenderPass", at = @At("HEAD"))
    private void test$pass(CallbackInfoReturnable<?> cir) {
        Reloads.unsubmitted++;
    }

    @Inject(method = "submit", at = @At("TAIL"))
    private void test$submit(CallbackInfo ci) {
        Reloads.unsubmitted = 0;
    }
}
