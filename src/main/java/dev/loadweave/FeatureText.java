package dev.loadweave;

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

    static MutableComponent blocked(Feature feature) {
        String reason = Settings.SYSTEM.unavailable(feature);
        return reason == null ? null : text("blocked." + reason).withStyle(ChatFormatting.GOLD);
    }

    static MutableComponent state(Feature feature, boolean on) {
        String key = !on ? "off" : feature == Feature.PACING ? "auto" : "on";
        return text(key).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }
}
