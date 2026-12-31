package dev.freeframes.optimize;

import dev.freeframes.entity.EntityMeshes;
import dev.freeframes.entity.MeshHook;
import net.minecraft.client.renderer.DynamicUniforms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DynamicUniforms.class)
abstract class MeshFrameMixin {
    @Inject(method = "reset", at = @At("HEAD"))
    private void freeframes$endFrame(CallbackInfo ci) {
        MeshHook.END_FRAME.ran();
        EntityMeshes.endFrame();
    }
}
