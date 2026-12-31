package dev.freeframes.gametest.mixin;

import java.util.concurrent.Phaser;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.fabricmc.fabric.impl.client.gametest.threading.ThreadingImpl", remap = false)
abstract class TestThreadMixin {
    @Shadow @Final public static Phaser PHASER;

    @Inject(method = "runTestThread", at = @At("RETURN"))
    private static void freeframes$waitUntilRegistered(CallbackInfo ci) {
        while (PHASER.getRegisteredParties() < 2) Thread.onSpinWait();
    }
}
