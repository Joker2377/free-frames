package dev.freeframes.transit.mixin;

import dev.freeframes.transit.Transit;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftServer.class)
abstract class LoginPackMixin {
    @Inject(method = "getServerResourcePack", at = @At("HEAD"), cancellable = true)
    private void transit$loginPack(CallbackInfoReturnable<Optional<MinecraftServer.ServerResourcePackInfo>> cir) {
        if (Transit.loginPack != null) cir.setReturnValue(Optional.of(Transit.loginPack));
    }
}
