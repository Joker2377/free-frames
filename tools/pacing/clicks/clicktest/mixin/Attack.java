package clicktest.mixin;

import clicktest.Clicks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Minecraft.class, priority = 100)
abstract class Attack {
    @Shadow protected int missTime;
    @Shadow public HitResult hitResult;

    @Inject(method = "tick", at = @At("HEAD"))
    private void clicks$tick(CallbackInfo ci) throws ReflectiveOperationException {
        Clicks.tick((Minecraft) (Object) this);
    }

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void clicks$tried(CallbackInfoReturnable<Boolean> cir) {
        Clicks.tried.incrementAndGet();
        if (hitResult != null && hitResult.getType() == HitResult.Type.MISS) Clicks.air.incrementAndGet();
        if (missTime > 0) Clicks.blocked.incrementAndGet();
    }

    @Inject(method = "startAttack", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;)V"))
    private void clicks$swung(CallbackInfoReturnable<Boolean> cir) {
        Clicks.swung.incrementAndGet();
    }
}
