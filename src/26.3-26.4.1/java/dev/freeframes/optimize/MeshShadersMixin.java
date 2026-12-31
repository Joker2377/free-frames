package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.freeframes.entity.EntityMeshes;
import dev.freeframes.entity.MeshHook;
import dev.freeframes.entity.MeshSources;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderManager.class)
abstract class MeshShadersMixin {
    @ModifyExpressionValue(method = "apply", at = @At(value = "FIELD", ordinal = 0,
        target = "Lnet/minecraft/client/renderer/ShaderManager$PendingResults;configs:Lnet/minecraft/client/renderer/ShaderManager$Configs;"))
    private ShaderManager.Configs freeframes$remember(ShaderManager.Configs configs, @Share("configs") LocalRef<ShaderManager.Configs> loaded) {
        loaded.set(configs);
        return configs;
    }

    @Inject(method = "apply", at = @At("RETURN"))
    private void freeframes$dropMeshes(CallbackInfo ci, @Share("configs") LocalRef<ShaderManager.Configs> loaded) {
        MeshHook.SHADERS.ran();
        MeshSources.use(loaded.get());
        EntityMeshes.reloaded();
    }
}
