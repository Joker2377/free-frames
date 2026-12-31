package dev.freeframes.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.texture.Stitcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Stitcher.Region.class)
abstract class AtlasRegionMixin {
    @Unique private int freeframes$failedWidth = Integer.MAX_VALUE;
    @Unique private int freeframes$failedHeight = Integer.MAX_VALUE;

    @Inject(method = "add", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;"),
            cancellable = true)
    private void freeframes$skipImpossible(CallbackInfoReturnable<Boolean> result,
            @Local(ordinal = 0) int width, @Local(ordinal = 1) int height) {
        if (width >= this.freeframes$failedWidth && height >= this.freeframes$failedHeight) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "add", at = @At("TAIL"))
    private void freeframes$rememberFailure(CallbackInfoReturnable<Boolean> result,
            @Local(ordinal = 0) int width, @Local(ordinal = 1) int height) {
        if (!result.getReturnValueZ()) {
            this.freeframes$failedWidth = width;
            this.freeframes$failedHeight = height;
        }
    }
}
