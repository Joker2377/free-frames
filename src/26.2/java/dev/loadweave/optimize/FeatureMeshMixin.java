package dev.loadweave.optimize;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.loadweave.entity.DrawOrder;
import dev.loadweave.entity.EntityMeshes;
import dev.loadweave.entity.MeshGroup;
import dev.loadweave.entity.MeshHook;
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
    @Unique private final List<MeshGroup> loadweave$groups = new ArrayList<>();
    @Unique private DrawOrder loadweave$order;

    @WrapOperation(method = "prepareGroup", at = @At(value = "NEW", target = "net/minecraft/client/renderer/feature/RenderTypeFeatureRenderer$Group"))
    private @org.spongepowered.asm.mixin.injection.Coerce Object loadweave$rememberOrder(net.minecraft.client.renderer.StagedVertexBuffer buffer, boolean reorder,
        Operation<Object> original) {
        Object group = original.call(buffer, reorder);
        if (group instanceof DrawOrder order) {
            MeshHook.ORDER.ran();
            loadweave$order = order;
        }
        return group;
    }

    @WrapOperation(method = "prepareGroup", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/feature/RenderTypeFeatureRenderer;buildGroup(Lnet/minecraft/client/renderer/feature/FeatureFrameContext;Ljava/util/List;)V"))
    private void loadweave$takeMeshes(RenderTypeFeatureRenderer<?> self, FeatureFrameContext context, List<?> submits, Operation<Void> original,
        @Local(argsOnly = true) boolean ordered) {
        MeshGroup group = null;
        if (self instanceof ModelFeatureRenderer) {
            @SuppressWarnings("unchecked") var models = (List<ModelFeatureRenderer.Submit<?>>) submits;
            group = EntityMeshes.models(models, ordered, loadweave$order, rest -> original.call(self, context, rest));
        } else if (self instanceof ItemFeatureRenderer) {
            @SuppressWarnings("unchecked") var items = (List<ItemFeatureRenderer.Submit>) submits;
            group = EntityMeshes.items(items, ordered, rest -> original.call(self, context, rest));
        } else {
            original.call(self, context, submits);
        }
        loadweave$groups.add(group);
    }

    @Inject(method = "executeGroup", at = @At(value = "INVOKE", target = "Ljava/util/List;get(I)Ljava/lang/Object;", ordinal = 1))
    private void loadweave$drawBefore(CallbackInfo ci, @Local(argsOnly = true) int index, @Local(ordinal = 1) int draw) {
        MeshHook.DRAW_BETWEEN.ran();
        loadweave$draw(index, draw);
    }

    @Inject(method = "executeGroup", at = @At("RETURN"))
    private void loadweave$drawRest(CallbackInfo ci, @Local(argsOnly = true) int index) {
        MeshHook.DRAW_REST.ran();
        loadweave$draw(index, Integer.MAX_VALUE);
    }

    @Unique
    private void loadweave$draw(int index, int upTo) {
        var group = index < loadweave$groups.size() ? loadweave$groups.get(index) : null;
        if (group != null) group.draw(upTo);
    }

    @Inject(method = "finishExecute", at = @At("HEAD"))
    private void loadweave$forget(CallbackInfo ci) {
        MeshHook.FINISH.ran();
        loadweave$groups.clear();
    }
}
