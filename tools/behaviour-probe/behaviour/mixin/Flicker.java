package behaviour.mixin;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
abstract class Flicker {
    @Shadow private float blockLightFlicker;

    @Inject(method = "tick", at = @At("RETURN"))
    private void behaviour$steady(CallbackInfo ci) {
        blockLightFlicker = 0;
    }
}
