package dev.freeframes.optimize;

import com.mojang.renderpearl.api.device.GpuSurface;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.CommandEncoderBackend;
import com.mojang.renderpearl.backend.vulkan.D3D12GpuSurface;
import dev.freeframes.FramePacing;
import dev.freeframes.PresentModes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(D3D12GpuSurface.class)
abstract class PacedWindowsSurfaceMixin {
    @Inject(method = {"configure", "close"}, at = @At("HEAD"))
    private void freeframes$release(CallbackInfo ci) {
        FramePacing.detach(this);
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
