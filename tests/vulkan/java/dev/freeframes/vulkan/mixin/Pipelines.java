package dev.freeframes.vulkan.mixin;

import dev.freeframes.vulkan.Reloads;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.mojang.blaze3d.vulkan.VulkanDevice")
abstract class Pipelines {
    @Inject(method = "clearPipelineCache", at = @At("HEAD"))
    private void test$destroy(CallbackInfo ci) {
        System.out.println("FREEFRAMES_PIPELINES unsubmitted=" + Reloads.unsubmitted);
        if (Reloads.unsubmitted > 0 && !Reloads.done) {
            System.out.println("FREEFRAMES_VULKAN_UNSAFE");
            System.out.flush();
            Runtime.getRuntime().halt(1);
        }
    }
}
