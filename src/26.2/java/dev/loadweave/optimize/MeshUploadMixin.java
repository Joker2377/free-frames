package dev.loadweave.optimize;

import dev.loadweave.entity.EntityMeshes;
import dev.loadweave.entity.MeshHook;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FeatureRenderDispatcher.class)
abstract class MeshUploadMixin {
    @Inject(method = "prepareFrameWithContext", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/StagedVertexBuffer;upload()V"))
    private void loadweave$upload(CallbackInfoReturnable<?> cir) {
        MeshHook.UPLOAD.ran();
        EntityMeshes.upload();
    }
}
