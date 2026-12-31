package dev.freeframes.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.freeframes.entity.MeshGroups;
import dev.freeframes.entity.MeshHook;
import dev.freeframes.entity.MeshPass;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderTypeFeatureRenderer.class)
abstract class FeatureDrawMixin {
    @Inject(method = "executeGroup", at = @At(value = "INVOKE", target = "Ljava/util/List;get(I)Ljava/lang/Object;", ordinal = 1))
    private void freeframes$drawBefore(CallbackInfo ci, @Local(argsOnly = true) RenderPass pass, @Local(argsOnly = true) int index, @Local(ordinal = 1) int draw) {
        MeshHook.DRAW_BETWEEN.ran();
        freeframes$draw(pass, index, draw);
    }

    @Inject(method = "executeGroup", at = @At("RETURN"))
    private void freeframes$drawRest(CallbackInfo ci, @Local(argsOnly = true) RenderPass pass, @Local(argsOnly = true) int index) {
        MeshHook.DRAW_REST.ran();
        freeframes$draw(pass, index, Integer.MAX_VALUE);
    }

    @Unique
    private void freeframes$draw(RenderPass pass, int index, int upTo) {
        var group = ((MeshGroups) this).freeframes$group(index);
        if (group != null) group.draw(upTo, new MeshPass(pass));
    }
}
