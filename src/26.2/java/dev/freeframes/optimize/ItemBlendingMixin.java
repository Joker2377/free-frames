package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemFeatureRenderer.Submit.class)
abstract class ItemBlendingMixin {
    @WrapOperation(method = "hasTranslucency", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderType;hasBlending()Z"))
    private boolean freeframes$askOncePerType(RenderType type, Operation<Boolean> original, @Share("opaque") LocalRef<RenderType> opaque) {
        if (type == opaque.get()) return false;
        boolean blends = original.call(type);
        if (!blends) opaque.set(type);
        return blends;
    }
}
