package behaviour.mixin;

import behaviour.Director;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class Frame {
    @Inject(method = "runTick", at = @At("RETURN"))
    private void behaviour$frame(CallbackInfo ci) {
        Director.frame((Minecraft) (Object) this);
    }
}
