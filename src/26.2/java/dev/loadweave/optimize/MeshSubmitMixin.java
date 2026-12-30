package dev.loadweave.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import dev.loadweave.entity.EntityMeshes;
import dev.loadweave.entity.MeshHook;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SubmitNodeCollection.class)
abstract class MeshSubmitMixin {
    @Inject(method = "submitModel", at = @At("HEAD"))
    private void loadweave$checkLayer(CallbackInfo ci, @Local(argsOnly = true) Model<?> model, @Local(argsOnly = true) Object state,
        @Local(argsOnly = true) RenderType type, @Local(argsOnly = true) TextureAtlasSprite sprite) {
        MeshHook.SUBMIT.ran();
        EntityMeshes.submitted(model, state, type, sprite);
    }
}
