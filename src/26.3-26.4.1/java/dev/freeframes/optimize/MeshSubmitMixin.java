package dev.freeframes.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import dev.freeframes.entity.EntityMeshes;
import dev.freeframes.entity.MeshHook;
import dev.freeframes.entity.SubmitParts;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.UvMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SubmitNodeCollection.class)
abstract class MeshSubmitMixin {
    @Inject(method = "submitModel", at = @At("HEAD"))
    private void freeframes$checkLayer(CallbackInfo ci, @Local(argsOnly = true) Model<?> model, @Local(argsOnly = true) Object state,
        @Local(argsOnly = true) RenderType type, @Local(argsOnly = true) UvMapping texture) {
        MeshHook.SUBMIT.ran();
        EntityMeshes.submitted(model, state, type, texture instanceof TextureAtlasSprite sprite ? sprite : null, SubmitParts.isLinear(texture));
    }
}
