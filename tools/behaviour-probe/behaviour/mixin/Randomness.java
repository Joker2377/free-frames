package behaviour.mixin;

import behaviour.Seeds;
import net.minecraft.world.level.levelgen.RandomSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RandomSupport.class)
abstract class Randomness {
    @Inject(method = "generateUniqueSeed", at = @At("HEAD"), cancellable = true)
    private static void behaviour$repeatable(CallbackInfoReturnable<Long> cir) {
        var seed = Seeds.next();
        if (seed != null) cir.setReturnValue(seed);
    }
}
