package dev.freeframes;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public enum Preset {
    MAXIMUM("maximum", Set.of()),
    LOW_CPU("lowCpu", Set.of(Feature.PACING)),
    ORIGINAL_SCREENS("originalScreens", Set.of(Feature.LOADING_PAGES, Feature.SMOOTH, Feature.TRANSITIONS, Feature.BACKGROUND)),
    OFF("off", Set.of(Feature.values()));

    public final String key;
    private final Set<Feature> without;

    Preset(String key, Set<Feature> without) {
        this.key = "preset." + key;
        this.without = without;
    }

    public EnumSet<Feature> features() {
        var features = EnumSet.allOf(Feature.class);
        features.removeAll(without);
        return features;
    }

    public static Preset of(Set<Feature> choices) {
        return List.of(values()).stream().filter(preset -> preset.features().equals(choices)).findFirst().orElse(null);
    }

    public static Preset after(Preset preset) {
        return preset == null ? MAXIMUM : values()[(preset.ordinal() + 1) % values().length];
    }
}
