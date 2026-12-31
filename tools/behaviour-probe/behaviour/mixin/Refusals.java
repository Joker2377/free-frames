package behaviour.mixin;

import behaviour.Effects;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.freeframes.entity.EntityMeshes")
abstract class Refusals {
    @Inject(method = "take", at = @At("RETURN"), require = 0)
    private static void behaviour$taken(ModelFeatureRenderer.Submit<?> submit, @Coerce Object group, int before, CallbackInfoReturnable<Boolean> cir) {
        Effects.taken(submit, cir.getReturnValueZ());
    }
}
