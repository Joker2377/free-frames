package behaviour.mixin;

import behaviour.Effects;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SoundManager.class, priority = 100)
abstract class Sounds {
    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void behaviour$count(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        if (Effects.count("sound " + sound.getIdentifier())) cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
    }
}
