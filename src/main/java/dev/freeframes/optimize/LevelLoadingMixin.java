package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.freeframes.loading.LoadingPages;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.server.level.progress.ChunkLoadStatusView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadingScreen.class)
abstract class LevelLoadingMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void freeframes$showWorld(CallbackInfo ci) {
        if (LoadingPages.previewing()) ci.cancel();
    }

    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/LevelLoadTracker;statusView()Lnet/minecraft/server/level/progress/ChunkLoadStatusView;"))
    private ChunkLoadStatusView freeframes$withoutMap(ChunkLoadStatusView map) {
        return LoadingPages.unified() ? null : map;
    }

    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/LevelLoadTracker;hasProgress()Z"))
    private boolean freeframes$withoutSecondBar(boolean progress) {
        return progress && !LoadingPages.unified();
    }
}
