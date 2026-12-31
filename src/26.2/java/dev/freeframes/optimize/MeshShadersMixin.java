package dev.freeframes.optimize;

import com.mojang.blaze3d.systems.GpuDevice;
import dev.freeframes.entity.EntityMeshes;
import dev.freeframes.entity.MeshHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GpuDevice.class)
abstract class MeshShadersMixin {
    @Inject(method = "clearPipelineCache", at = @At("HEAD"))
    private void freeframes$dropPipelines(CallbackInfo ci) {
        MeshHook.SHADERS.ran();
        EntityMeshes.reloaded();
    }
}
