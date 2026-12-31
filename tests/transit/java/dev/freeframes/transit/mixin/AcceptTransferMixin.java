package dev.freeframes.transit.mixin;

import dev.freeframes.transit.Transit;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftServer.class)
abstract class AcceptTransferMixin {
    @Inject(method = "acceptsTransfers", at = @At("HEAD"), cancellable = true)
    private void transit$accept(CallbackInfoReturnable<Boolean> cir) {
        if (Transit.loginPack != null) cir.setReturnValue(true);
    }
}
