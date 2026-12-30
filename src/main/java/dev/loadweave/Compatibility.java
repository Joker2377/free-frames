package dev.loadweave;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

public record Compatibility(Set<String> mods, boolean game262, int processors) {
    private static final List<String> RELOAD_SCREENS = List.of("rrls", "fastpackload", "forcecloseworldloadingscreen", "quick-pack", "feather_legacy");
    private static final List<String> LOADING_LOOKS = List.of("fancymenu", "drippyloadingscreen", "bedrockify", "dark-loading-screen", "puzzle");
    private static final List<String> LANGUAGE_SWITCHES = List.of("languagereload", "language-reload");

    private static final List<String> MODEL_SHAPES = List.of("entity_model_features", "bendy-lib", "bendable_cuboids", "skinlayers3d", "spa_packs",
        "resolutionscaler", "entity_texture_features", "fusion", "hmi_animations", "punchy", "physicsmod", "geckolib");
    private static final List<String> BLOCK_EFFECTS = List.of("asyncparticles", "visuality", "particlerain", "particular", "polytone", "subtle_effects");

    private static final Map<Feature, List<List<String>>> SAME_JOB = Map.ofEntries(
        Map.entry(Feature.MESHES, List.of(MODEL_SHAPES)),
        Map.entry(Feature.AMBIENT, List.of(BLOCK_EFFECTS)),
        Map.entry(Feature.SHAPES, List.of(List.of("modernfix"))),
        Map.entry(Feature.ATLAS, List.of(List.of("modernfix"))),
        Map.entry(Feature.REPORT, List.of(List.of("modernfix", "polydium", "stfu"))),
        Map.entry(Feature.FAST_LANGUAGE, List.of(LANGUAGE_SWITCHES)),
        Map.entry(Feature.TRANSLATIONS, List.of(LANGUAGE_SWITCHES, List.of("polydium"))),
        Map.entry(Feature.FONTS, List.of(List.of("modernfix", "fastpackload"))),
        Map.entry(Feature.ZIP, List.of(List.of("fastpackload", "quick-pack", "polydium"))),
        Map.entry(Feature.TRANSITIONS, List.of(List.of("noloadingscreen", "forcecloseworldloadingscreen"))),
        Map.entry(Feature.LOADING_PAGES, List.of(RELOAD_SCREENS, LOADING_LOOKS)),
        Map.entry(Feature.BACKGROUND, List.of(RELOAD_SCREENS, List.of("polydium"))));

    public static Compatibility detect() {
        var mods = new HashSet<String>();
        boolean game262 = false;
        for (var mod : FabricLoader.getInstance().getAllMods()) {
            var meta = mod.getMetadata();
            mods.add(meta.getId());
            if (meta.getId().equals("minecraft")) game262 = meta.getVersion().getFriendlyString().equals("26.2");
        }
        return new Compatibility(Set.copyOf(mods), game262, Runtime.getRuntime().availableProcessors());
    }

    public Set<Feature> available() {
        var features = EnumSet.allOf(Feature.class);
        features.removeIf(f -> unavailable(f) != null);
        return Set.copyOf(features);
    }

    public String unavailable(Feature feature) {
        for (var ids : SAME_JOB.getOrDefault(feature, List.of())) {
            if (ids.stream().anyMatch(mods::contains)) return "other";
        }
        return switch (feature) {
            case REPORT -> processors < DevicePolicy.REPORT_PROCESSORS ? "cpu" : null;
            case MESHES, PACING, RELOAD_FIX, SKY_FIX -> game262 ? null : "version";
            default -> null;
        };
    }
}
