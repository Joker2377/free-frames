package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.freeframes.Feature;
import dev.freeframes.Log;
import dev.freeframes.ReloadListeners;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.locale.Language;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LanguageSelectScreen.class)
abstract class LanguageSwitchMixin {
    @WrapOperation(method = "onDone", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Minecraft;reloadResourcePacks()Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Void> freeframes$languageOnly(Minecraft client, Operation<CompletableFuture<Void>> original) {
        if (!Feature.FAST_LANGUAGE.active() || ReloadListeners.foreign()
                || ((GuiOverlayAccess)client.gui).freeframes$actualOverlay() != null || !client.isGameLoadFinished()) {
            return original.call(client);
        }
        Language old = Language.getInstance();
        try {
            client.getLanguageManager().onResourceManagerReload(client.getResourceManager());
            if (Language.getInstance() != old) return CompletableFuture.completedFuture(null);
        } catch (RuntimeException e) {
            Log.LOG.warn("Language switch needs a full reload", e);
        }
        return original.call(client);
    }
}
