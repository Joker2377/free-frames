package dev.loadweave.optimize;

import dev.loadweave.ExtractedSky;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderState.class)
abstract class SkyStateMixin implements ExtractedSky {
    @Unique private boolean loadweave$extracted;

    @Override
    public boolean loadweave$extracted() {
        return loadweave$extracted;
    }

    @Override
    public void loadweave$extracted(boolean extracted) {
        loadweave$extracted = extracted;
    }

    @Inject(method = "reset", at = @At("HEAD"))
    private void loadweave$forget(CallbackInfo ci) {
        loadweave$extracted = false;
    }
}
