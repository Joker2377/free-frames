package dev.loadweave.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.CommandEncoderBackend;
import com.mojang.blaze3d.systems.GpuSurface;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vulkan.VulkanDevice;
import com.mojang.blaze3d.vulkan.VulkanGpuSurface;
import dev.loadweave.DevicePolicy;
import dev.loadweave.FramePacing;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkPhysicalDeviceMemoryProperties;
import org.lwjgl.vulkan.VkSurfaceCapabilitiesKHR;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanGpuSurface.class)
abstract class PacedSurfaceMixin {
    @Shadow @Final private VulkanDevice device;

    @Inject(method = {"configure", "close"}, at = @At("HEAD"))
    private void loadweave$release(CallbackInfo ci) {
        FramePacing.detach(this);
    }

    @ModifyArg(method = "configure",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;minImageCount(I)Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;"))
    private int loadweave$spareImages(int count, @Local(argsOnly = true) GpuSurface.Configuration config,
                                     @Local VkSurfaceCapabilitiesKHR capabilities) {
        if (!FramePacing.supports(device.getDeviceInfo(), config)) return count;
        return DevicePolicy.imageCount(count, capabilities.maxImageCount(), config.width(), config.height(), loadweave$videoMemory());
    }

    @Unique
    private long loadweave$videoMemory() {
        try (var stack = MemoryStack.stackPush()) {
            var memory = VkPhysicalDeviceMemoryProperties.malloc(stack);
            VK10.vkGetPhysicalDeviceMemoryProperties(device.vkDevice().getPhysicalDevice(), memory);
            long largest = 0;
            for (int i = 0; i < memory.memoryHeapCount(); i++) {
                var heap = memory.memoryHeaps(i);
                if ((heap.flags() & VK10.VK_MEMORY_HEAP_DEVICE_LOCAL_BIT) != 0) largest = Math.max(largest, heap.size());
            }
            return largest;
        }
    }

    @Inject(method = "configure", at = @At("RETURN"))
    private void loadweave$configured(GpuSurface.Configuration config, CallbackInfo ci) {
        if (FramePacing.supports(device.getDeviceInfo(), config)) FramePacing.attach(this);
    }

    @Inject(method = "blitFromTexture", at = @At("RETURN"))
    private void loadweave$frameEnded(CommandEncoderBackend encoder, GpuTextureView texture, CallbackInfo ci) {
        FramePacing.present(this, encoder);
    }
}
