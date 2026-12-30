package dev.loadweave.optimize;

import dev.loadweave.entity.EntityMeshes;
import net.minecraft.client.renderer.DynamicUniforms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DynamicUniforms.class)
abstract class MeshFrameMixin {
    @Inject(method = "reset", at = @At("HEAD"))
    private void loadweave$endFrame(CallbackInfo ci) {
        EntityMeshes.endFrame();
    }
}
