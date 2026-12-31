package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.freeframes.Feature;
import dev.freeframes.ReportWarmup;
import net.minecraft.client.main.Main;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Main.class)
abstract class StartupMixin {
    @WrapOperation(method = "main", at = @At(value = "INVOKE", target = "Lnet/minecraft/CrashReport;preload()V"))
    private static void freeframes$start(Operation<Void> original, @Share("report") LocalRef<ReportWarmup> report) {
        if (Feature.REPORT.active()) report.set(new ReportWarmup(() -> original.call()));
        else original.call();
    }

    @Inject(method = "main", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/Bootstrap;validate()V"))
    private static void freeframes$finish(CallbackInfo ci, @Share("report") LocalRef<ReportWarmup> report) {
        if (report.get() != null) report.get().finish();
    }
}
