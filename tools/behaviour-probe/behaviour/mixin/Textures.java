package behaviour.mixin;

import net.minecraft.client.renderer.texture.TextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TextureManager.class, priority = 100)
abstract class Textures {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void behaviour$keepFirstFrame(CallbackInfo ci) {
        ci.cancel();
    }
}
