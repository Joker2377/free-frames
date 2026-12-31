package dev.freeframes;

import java.util.EnumSet;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

public record Compatibility(boolean game262, int processors) {
    public static Compatibility detect() {
        boolean game262 = FabricLoader.getInstance().getModContainer("minecraft")
            .map(game -> game.getMetadata().getVersion().getFriendlyString().equals("26.2")).orElse(false);
        return new Compatibility(game262, Runtime.getRuntime().availableProcessors());
    }

    public Set<Feature> available() {
        var features = EnumSet.allOf(Feature.class);
        features.removeIf(feature -> unavailable(feature) != null);
        return Set.copyOf(features);
    }

    public String unavailable(Feature feature) {
        return switch (feature) {
            case REPORT -> processors < DevicePolicy.REPORT_PROCESSORS ? "cpu" : null;
            case MESHES, PACING, RELOAD_FIX, SKY_FIX -> game262 ? null : "version";
            default -> null;
        };
    }
}
