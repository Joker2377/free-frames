package dev.freeframes.optimize;

import dev.freeframes.ExtractedSky;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderState.class)
abstract class SkyStateMixin implements ExtractedSky {
    @Unique private boolean freeframes$extracted;

    @Override
    public boolean freeframes$extracted() {
        return freeframes$extracted;
    }

    @Override
    public void freeframes$extracted(boolean extracted) {
        freeframes$extracted = extracted;
    }

    @Inject(method = "reset", at = @At("HEAD"))
    private void freeframes$forget(CallbackInfo ci) {
        freeframes$extracted = false;
    }
}
