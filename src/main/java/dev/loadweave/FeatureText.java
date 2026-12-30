package dev.loadweave;

import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

final class FeatureText {
    private FeatureText() {}

    static MutableComponent text(String key, Object... values) {
        return Component.translatable("loadweave." + key, values);
    }

    static MutableComponent name(Feature feature) {
        return text(feature.key);
    }

    static MutableComponent notice(Feature feature) {
        String reason = Settings.SYSTEM.unavailable(feature);
        if (reason != null) return text("blocked." + reason).withStyle(ChatFormatting.GOLD);
        var mods = feature.others();
        if (mods.isEmpty()) return null;
        var names = mods.stream().map(FeatureText::modName).collect(Collectors.joining(", "));
        return text(feature.yields() ? "blocked.other" : "blocked.part", names).withStyle(ChatFormatting.GOLD);
    }

    private static String modName(String id) {
        return FabricLoader.getInstance().getModContainer(id).map(mod -> mod.getMetadata().getName()).orElse(id);
    }

    static MutableComponent state(boolean on) {
        return text(on ? "on" : "off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }
}
