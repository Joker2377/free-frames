package dev.freeframes.optimize;

import dev.freeframes.entity.EntityMeshes;
import dev.freeframes.entity.MeshHook;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FeatureRenderDispatcher.class)
abstract class MeshUploadMixin {
    @Inject(method = "prepareFrameWithContext", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/StagedVertexBuffer;upload()V"))
    private void freeframes$upload(CallbackInfoReturnable<?> cir) {
        MeshHook.UPLOAD.ran();
        EntityMeshes.upload();
    }
}
