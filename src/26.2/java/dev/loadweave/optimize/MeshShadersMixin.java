package dev.loadweave.optimize;

import com.mojang.blaze3d.systems.GpuDevice;
import dev.loadweave.entity.EntityMeshes;
import dev.loadweave.entity.MeshHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GpuDevice.class)
abstract class MeshShadersMixin {
    @Inject(method = "clearPipelineCache", at = @At("HEAD"))
    private void loadweave$dropPipelines(CallbackInfo ci) {
        MeshHook.SHADERS.ran();
        EntityMeshes.reloaded();
    }
}
