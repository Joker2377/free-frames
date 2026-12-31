package dev.freeframes.check.mixin;

import dev.freeframes.check.PackCheck;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLanguage.class)
abstract class LanguageProbe {
    @Inject(method = "loadFrom", at = @At("HEAD"))
    private static void check$load(ResourceManager resources, List<String> codes, boolean rtl, CallbackInfoReturnable<ClientLanguage> cir) {
        Minecraft client = Minecraft.getInstance();
        if (client == null) return;
        (client.isSameThread() ? PackCheck.mainReads : PackCheck.workerReads).incrementAndGet();
        if (codes.contains("lw_zz")) System.out.println("FREEFRAMES_MISSING_LANGUAGE " + codes + " main=" + client.isSameThread());
    }
}
