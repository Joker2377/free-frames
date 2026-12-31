package dev.freeframes.verify.mixin;

import dev.freeframes.verify.Check;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpriteLoader.class)
abstract class AtlasProbe {
    @Shadow @Final private Identifier location;

    @Inject(method = "stitch", at = @At("RETURN"))
    private void verify$layout(CallbackInfoReturnable<SpriteLoader.Preparations> cir) {
        if (Check.record) Check.atlas(this.location, cir.getReturnValue());
    }
}
