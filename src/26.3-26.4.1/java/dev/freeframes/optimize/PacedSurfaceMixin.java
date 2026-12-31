package dev.freeframes.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.device.GpuSurface;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.CommandEncoderBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSurface;
import dev.freeframes.FramePacing;
import dev.freeframes.PresentModes;
import org.lwjgl.vulkan.VkSurfaceCapabilitiesKHR;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanGpuSurface.class)
abstract class PacedSurfaceMixin {
    @Shadow @Final private VulkanDevice device;

    @Inject(method = {"configure", "close"}, at = @At("HEAD"))
    private void freeframes$release(CallbackInfo ci) {
        FramePacing.detach(this);
    }

    @ModifyArg(method = "configure",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;minImageCount(I)Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;"))
    private int freeframes$spareImages(int count, @Local(argsOnly = true) GpuSurface.Configuration config,
                                     @Local VkSurfaceCapabilitiesKHR capabilities) {
        if (!PresentModes.canPace(config)) return count;
        return FramePacing.imageCount(count, capabilities.maxImageCount(), config.width(), config.height(), device.vkDevice());
    }

    @Inject(method = "configure", at = @At("RETURN"))
    private void freeframes$configured(GpuSurface.Configuration config, CallbackInfo ci) {
        if (PresentModes.canPace(config)) FramePacing.attach(this);
    }

    @Inject(method = "blitFromTexture", at = @At("RETURN"))
    private void freeframes$frameEnded(CommandEncoderBackend encoder, GpuTextureView texture, CallbackInfo ci) {
        FramePacing.present(this, encoder);
    }
}
