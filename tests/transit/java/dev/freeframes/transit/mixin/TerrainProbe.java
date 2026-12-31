package dev.freeframes.transit.mixin;

import dev.freeframes.transit.Transit;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadingScreen.class)
abstract class TerrainProbe {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void transit$drawn(CallbackInfo ci) {
        Transit.terrainDrawn++;
    }
}
