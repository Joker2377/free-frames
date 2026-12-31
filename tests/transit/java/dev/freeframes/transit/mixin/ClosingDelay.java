package dev.freeframes.transit.mixin;

import dev.freeframes.transit.Transit;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelLoadTracker.class)
abstract class ClosingDelay {
    @ModifyVariable(method = "<init>(J)V", at = @At(value = "INVOKE", target = "Ljava/lang/Object;<init>()V", shift = At.Shift.AFTER), argsOnly = true)
    private long transit$keepOpen(long delay) {
        return Math.max(delay, Transit.closingDelay());
    }
}
