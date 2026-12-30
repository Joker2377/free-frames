package dev.loadweave.vulkan.mixin;

import dev.loadweave.vulkan.Reloads;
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
        System.out.println("LOADWEAVE_PIPELINES unsubmitted=" + Reloads.unsubmitted);
        if (Reloads.unsubmitted > 0 && !Reloads.done) {
            System.out.println("LOADWEAVE_VULKAN_UNSAFE");
            System.out.flush();
            Runtime.getRuntime().halt(1);
        }
    }
}
