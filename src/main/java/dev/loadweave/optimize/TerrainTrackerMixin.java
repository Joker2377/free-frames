package dev.loadweave.optimize;

import dev.loadweave.loading.TerrainPreview;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadTracker.class)
abstract class TerrainTrackerMixin implements TerrainPreview {
    @Unique private boolean loadweave$received;

    @Shadow public abstract Runnable getPlayerCompiledSectionCallback();

    @Inject(method = "startClientLoad", at = @At("HEAD"))
    private void loadweave$reset(CallbackInfo ci) {
        loadweave$received = false;
    }

    @Inject(method = "loadingPacketsReceived", at = @At("RETURN"))
    private void loadweave$spawnReceived(CallbackInfo ci) {
        loadweave$received = true;
    }

    @Override
    public boolean loadweave$playerSectionBuilt() {
        return loadweave$received && getPlayerCompiledSectionCallback() == null;
    }
}
