package behaviour.mixin;

import behaviour.Effects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.loadweave.AmbientArea")
abstract class AmbientSwitch {
    @Inject(method = {"scan", "hasEffect"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void behaviour$plain(CallbackInfoReturnable<Boolean> cir) {
        Effects.asked++;
        if (Effects.plain) cir.setReturnValue(true);
    }
}
