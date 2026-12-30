package behaviour.mixin;

import behaviour.Effects;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ParticleEngine.class, priority = 100)
abstract class Particles {
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void behaviour$count(Particle particle, CallbackInfo ci) {
        if (Effects.count(particle.getClass().getName())) ci.cancel();
    }
}
