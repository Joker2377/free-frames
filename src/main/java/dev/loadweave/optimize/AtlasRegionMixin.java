package dev.loadweave.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.texture.Stitcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Stitcher.Region.class)
abstract class AtlasRegionMixin {
    @Unique private int loadweave$failedWidth = Integer.MAX_VALUE;
    @Unique private int loadweave$failedHeight = Integer.MAX_VALUE;

    @Inject(method = "add", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;"),
            cancellable = true)
    private void loadweave$skipImpossible(CallbackInfoReturnable<Boolean> result,
            @Local(ordinal = 0) int width, @Local(ordinal = 1) int height) {
        if (width >= this.loadweave$failedWidth && height >= this.loadweave$failedHeight) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "add", at = @At("TAIL"))
    private void loadweave$rememberFailure(CallbackInfoReturnable<Boolean> result,
            @Local(ordinal = 0) int width, @Local(ordinal = 1) int height) {
        if (!result.getReturnValueZ()) {
            this.loadweave$failedWidth = width;
            this.loadweave$failedHeight = height;
        }
    }
}
