package dev.freeframes.optimize;

import dev.freeframes.loading.TerrainPreview;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadTracker.class)
abstract class TerrainTrackerMixin implements TerrainPreview {
    @Unique private boolean freeframes$received;

    @Shadow public abstract Runnable getPlayerCompiledSectionCallback();

    @Inject(method = "startClientLoad", at = @At("HEAD"))
    private void freeframes$reset(CallbackInfo ci) {
        freeframes$received = false;
    }

    @Inject(method = "loadingPacketsReceived", at = @At("RETURN"))
    private void freeframes$spawnReceived(CallbackInfo ci) {
        freeframes$received = true;
    }

    @Override
    public boolean freeframes$playerSectionBuilt() {
        return freeframes$received && getPlayerCompiledSectionCallback() == null;
    }
}
