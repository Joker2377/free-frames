package dev.freeframes.transit.mixin;

import dev.freeframes.transit.Transit;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class ScreenProbe {
    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"))
    private void transit$requested(CallbackInfo ci) {
        if (!((Object) this instanceof LevelLoadingScreen)) return;
        Transit.terrainFrames++;
    }
}
