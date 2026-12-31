package behaviour.mixin;

import behaviour.Styling;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.SimpleReloadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SimpleReloadInstance.class)
abstract class Listeners {
    @Inject(method = "startTasks", at = @At("HEAD"))
    private void behaviour$started(CallbackInfo ci, @Local(argsOnly = true) List<PreparableReloadListener> listeners) {
        Styling.reloading(listeners);
    }
}
