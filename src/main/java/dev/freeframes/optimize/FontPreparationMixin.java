package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.freeframes.PreparedFonts;
import dev.freeframes.Feature;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.gui.font.FontOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FontManager.class)
abstract class FontPreparationMixin {
    @Shadow private static Set<FontOption> getFontOptions(Options options) {
        throw new AssertionError();
    }

    @ModifyExpressionValue(method = "reload", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/font/FontManager;prepare(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<?> freeframes$prepare(CompletableFuture<?> future, @Local(argsOnly = true, ordinal = 0) Executor worker,
            @Share("fonts") LocalRef<PreparedFonts> shared) {
        var client = Minecraft.getInstance();
        if (!Feature.FONTS.active() || client == null ||
                client.options == null || !client.isSameThread()) return future;
        var fonts = new PreparedFonts(getFontOptions(client.options), client.getTextureManager());
        shared.set(fonts);
        return future.thenApplyAsync(batch -> {
            if (batch instanceof FontBatchAccess access) fonts.prepare(access.freeframes$sets());
            return batch;
        }, worker);
    }

    @WrapOperation(method = "reload", at = @At(value = "INVOKE",
        target = "Ljava/util/concurrent/CompletableFuture;thenAcceptAsync(Ljava/util/function/Consumer;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Void> freeframes$apply(CompletableFuture<?> stage, Consumer<Object> callback, Executor main,
            Operation<CompletableFuture<Void>> original, @Share("fonts") LocalRef<PreparedFonts> shared) {
        PreparedFonts fonts = shared.get();
        if (fonts == null) return original.call(stage, callback, main);
        Consumer<Object> apply = batch -> fonts.apply(() -> callback.accept(batch));
        return original.call(stage, apply, main);
    }
}
