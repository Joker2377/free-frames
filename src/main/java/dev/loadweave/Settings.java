package dev.loadweave;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

public final class Settings {
    public static final Compatibility SYSTEM = Compatibility.detect();
    private static final SettingsFile FILE = new SettingsFile(FabricLoader.getInstance().getConfigDir().resolve("loadweave.json"));
    private static final Set<Feature> AVAILABLE = SYSTEM.available();
    private static final Set<Feature> STARTUP = load();
    private static volatile Set<Feature> selected = STARTUP;

    private Settings() {}

    private static Set<Feature> load() {
        try {
            return FILE.load();
        } catch (IOException failure) {
            Log.LOG.warn("Cannot read loadweave.json. Optional optimizations disabled.", failure);
            return Set.of(Feature.RELOAD_FIX, Feature.SKY_FIX);
        }
    }

    public static boolean active(Feature feature) {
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
