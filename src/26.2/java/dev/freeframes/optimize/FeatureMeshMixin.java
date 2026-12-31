package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.freeframes.entity.DrawOrder;
import dev.freeframes.entity.EntityMeshes;
import dev.freeframes.entity.MeshGroup;
import dev.freeframes.entity.MeshHook;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderTypeFeatureRenderer.class)
abstract class FeatureMeshMixin {
    @Unique private final List<MeshGroup> freeframes$groups = new ArrayList<>();
    @Unique private DrawOrder freeframes$order;

    @WrapOperation(method = "prepareGroup", at = @At(value = "NEW", target = "net/minecraft/client/renderer/feature/RenderTypeFeatureRenderer$Group"))
    private @org.spongepowered.asm.mixin.injection.Coerce Object freeframes$rememberOrder(net.minecraft.client.renderer.StagedVertexBuffer buffer, boolean reorder,
        Operation<Object> original) {
        Object group = original.call(buffer, reorder);
        if (group instanceof DrawOrder order) {
            MeshHook.ORDER.ran();
            freeframes$order = order;
        }
        return group;
    }

    @WrapOperation(method = "prepareGroup", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/feature/RenderTypeFeatureRenderer;buildGroup(Lnet/minecraft/client/renderer/feature/FeatureFrameContext;Ljava/util/List;)V"))
    private void freeframes$takeMeshes(RenderTypeFeatureRenderer<?> self, FeatureFrameContext context, List<?> submits, Operation<Void> original,
        @Local(argsOnly = true) boolean ordered) {
        MeshGroup group = null;
        if (self instanceof ModelFeatureRenderer) {
            @SuppressWarnings("unchecked") var models = (List<ModelFeatureRenderer.Submit<?>>) submits;
            group = EntityMeshes.models(models, ordered, freeframes$order, rest -> original.call(self, context, rest));
        } else if (self instanceof ItemFeatureRenderer) {
            @SuppressWarnings("unchecked") var items = (List<ItemFeatureRenderer.Submit>) submits;
            group = EntityMeshes.items(items, ordered, rest -> original.call(self, context, rest));
        } else {
            original.call(self, context, submits);
        }
        freeframes$groups.add(group);
    }

    @Inject(method = "executeGroup", at = @At(value = "INVOKE", target = "Ljava/util/List;get(I)Ljava/lang/Object;", ordinal = 1))
    private void freeframes$drawBefore(CallbackInfo ci, @Local(argsOnly = true) int index, @Local(ordinal = 1) int draw) {
        MeshHook.DRAW_BETWEEN.ran();
        freeframes$draw(index, draw);
    }

    @Inject(method = "executeGroup", at = @At("RETURN"))
    private void freeframes$drawRest(CallbackInfo ci, @Local(argsOnly = true) int index) {
        MeshHook.DRAW_REST.ran();
        freeframes$draw(index, Integer.MAX_VALUE);
    }

    @Unique
    private void freeframes$draw(int index, int upTo) {
        var group = index < freeframes$groups.size() ? freeframes$groups.get(index) : null;
        if (group != null) group.draw(upTo);
    }

    @Inject(method = "finishExecute", at = @At("HEAD"))
    private void freeframes$forget(CallbackInfo ci) {
        MeshHook.FINISH.ran();
        freeframes$groups.clear();
    }
}
