package dev.freeframes;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumSet;
import java.util.Set;

final class SettingsFile {
    private final Path path;
    private final Path earlier;

    SettingsFile(Path path, Path earlier) {
        this.path = path;
        this.earlier = earlier;
    }

    private JsonObject read() throws IOException {
        var source = Files.exists(path) ? path : earlier;
        if (Files.notExists(source)) return new JsonObject();
        try (var reader = Files.newBufferedReader(source)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (RuntimeException failure) {
            throw new IOException("Invalid settings in " + source.getFileName(), failure);
        }
    }

    Set<Feature> load() throws IOException {
        var config = read();
        var enabled = EnumSet.noneOf(Feature.class);
        for (Feature feature : Feature.values()) {
            var entry = config.get(feature.key);
            if (entry == null || entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isBoolean() && entry.getAsBoolean()) {
                enabled.add(feature);
            }
        }
        return Set.copyOf(enabled);
    }

    void write(Set<Feature> changes) throws IOException {
        var updated = read();
        for (Feature feature : Feature.values()) updated.addProperty(feature.key, changes.contains(feature));
        var parent = path.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        var pending = Files.createTempFile(parent, "freeframes-", ".tmp");
        try {
            var json = new GsonBuilder().setPrettyPrinting().create().toJson(updated);
            Files.writeString(pending, json + "\n");
            try {
                Files.move(pending, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(pending, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(pending);
        }
    }
}
