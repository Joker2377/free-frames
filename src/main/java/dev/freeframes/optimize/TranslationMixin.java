package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.freeframes.TranslationPlan;
import dev.freeframes.Feature;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Stream;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.locale.Language;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.PreparableReloadListener.PreparationBarrier;
import net.minecraft.server.packs.resources.PreparableReloadListener.SharedState;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.profiling.Profiler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LanguageManager.class)
abstract class TranslationMixin implements ResourceManagerReloadListener {
    @Shadow @Final private static LanguageInfo DEFAULT_LANGUAGE;
    @Shadow public abstract String getSelected();
    @Shadow private static Map<String, LanguageInfo> extractLanguages(Stream<PackResources> packs) {
        throw new AssertionError();
    }

    @Unique private TranslationPlan freeframes$plan;

    @Override
    public CompletableFuture<Void> reload(SharedState state, Executor worker, PreparationBarrier barrier, Executor main) {
        if (!Feature.TRANSLATIONS.active()) {
            return ResourceManagerReloadListener.super.reload(state, worker, barrier, main);
        }
        String code = getSelected();
        ResourceManager manager = state.resourceManager();
        return CompletableFuture.supplyAsync(() -> freeframes$prepare(manager, code), worker)
            .thenCompose(barrier::wait)
            .thenAcceptAsync(plan -> {
                var profiler = Profiler.get();
                profiler.push("listener");
                this.freeframes$plan = plan.orElse(null);
                try {
                    onResourceManagerReload(manager);
                } finally {
                    this.freeframes$plan = null;
                    profiler.pop();
                }
            }, main);
    }

    @Unique
    private static Optional<TranslationPlan> freeframes$prepare(ResourceManager manager, String code) {
        try {
            Map<String, LanguageInfo> languages = extractLanguages(manager.listPacks());
            List<String> stack = new ArrayList<>(2);
            stack.add(Language.DEFAULT);
            boolean rtl = DEFAULT_LANGUAGE.bidirectional();
            LanguageInfo selected = languages.get(code);
            if (!Language.DEFAULT.equals(code) && selected != null) {
                stack.add(code);
                rtl = selected.bidirectional();
            }
            var loaded = ClientLanguage.loadFrom(manager, stack, rtl);
            return Optional.of(new TranslationPlan(manager, languages, List.copyOf(stack), rtl, loaded));
        } catch (RuntimeException failure) {
            return Optional.empty();
        }
    }

    @WrapOperation(method = "onResourceManagerReload", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/resources/language/LanguageManager;extractLanguages(Ljava/util/stream/Stream;)Ljava/util/Map;"))
    private Map<String, LanguageInfo> freeframes$metadata(Stream<PackResources> packs,
            Operation<Map<String, LanguageInfo>> original, @Local(argsOnly = true) ResourceManager current) {
        var plan = this.freeframes$plan;
        return plan != null && plan.source() == current ? plan.languages() : original.call(packs);
    }

    @WrapOperation(method = "onResourceManagerReload", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/resources/language/ClientLanguage;loadFrom(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/List;Z)Lnet/minecraft/client/resources/language/ClientLanguage;"))
    private ClientLanguage freeframes$translations(ResourceManager manager, List<String> codes, boolean rtl,
            Operation<ClientLanguage> original) {
        var plan = this.freeframes$plan;
        this.freeframes$plan = null;
        return plan != null && plan.matches(manager, codes, rtl) ? plan.language() : original.call(manager, codes, rtl);
    }
}
