package dev.freeframes.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import dev.freeframes.ReloadListeners;
import java.util.List;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.SimpleReloadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SimpleReloadInstance.class)
abstract class ReloadListenersMixin {
    @Inject(method = "startTasks", at = @At("HEAD"))
    private void freeframes$listeners(CallbackInfo ci, @Local(argsOnly = true) List<PreparableReloadListener> listeners) {
        ReloadListeners.started(listeners);
    }
}
