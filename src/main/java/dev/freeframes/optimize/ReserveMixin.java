package dev.freeframes.optimize;

import dev.freeframes.ReportWarmup;
import net.minecraft.CrashReport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CrashReport.class)
abstract class ReserveMixin {
    @Inject(method = "preload", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/MemoryReserve;allocate()V", shift = At.Shift.AFTER))
    private static void freeframes$reserved(CallbackInfo ci) {
        ReportWarmup.reserveAllocated();
    }
}
