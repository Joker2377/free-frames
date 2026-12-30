package dev.loadweave.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import dev.loadweave.ExtractedSky;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class SkyPassMixin {
    @Inject(method = "lambda$addSkyPass$0", at = @At("HEAD"), cancellable = true)
    private void loadweave$needsState(CallbackInfo ci, @Local(argsOnly = true) SkyRenderState sky) {
        if (!((ExtractedSky) sky).loadweave$extracted()) ci.cancel();
    }
}
