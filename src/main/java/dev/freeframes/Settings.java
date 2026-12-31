package dev.freeframes;

import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

public final class Settings {
    public static final Compatibility SYSTEM = Compatibility.detect();
    private static final SettingsFile FILE = new SettingsFile(file("freeframes.json"), file("loadweave.json"));
    private static final Set<Feature> AVAILABLE = SYSTEM.available();
    private static final Set<Feature> STARTUP = load();
    private static volatile Set<Feature> selected = STARTUP;

    private Settings() {}

    private static Path file(String name) {
        return FabricLoader.getInstance().getConfigDir().resolve(name);
    }

    private static Set<Feature> load() {
        try {
            return FILE.load();
        } catch (IOException failure) {
            Log.LOG.warn("Cannot read the settings. Optional optimizations disabled.", failure);
            return Set.of(Feature.RELOAD_FIX, Feature.SKY_FIX);
        }
    }

    static boolean chosen(Feature feature) {
        return AVAILABLE.contains(feature) && (feature.restart ? STARTUP : selected).contains(feature);
    }

    public static EnumSet<Feature> copy() {
        var result = EnumSet.noneOf(Feature.class);
        result.addAll(selected);
        return result;
    }

    public static void save(Set<Feature> changes) throws IOException {
        var next = Set.copyOf(changes);
        FILE.write(next);
        selected = next;
    }
}
