package turning.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import turning.Turning;

@Mixin(Minecraft.class)
abstract class FrameMixin {
    @Inject(method = "runTick", at = @At("RETURN"))
    private void turning$frame(CallbackInfo ci) throws Exception {
        Turning.frame((Minecraft) (Object) this);
    }
}
