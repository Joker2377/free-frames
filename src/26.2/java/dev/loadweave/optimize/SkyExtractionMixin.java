package dev.loadweave.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import dev.loadweave.ExtractedSky;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
abstract class SkyExtractionMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void loadweave$remember(CallbackInfo ci, @Local(argsOnly = true) SkyRenderState sky) {
        ((ExtractedSky) sky).loadweave$extracted(true);
    }
}
