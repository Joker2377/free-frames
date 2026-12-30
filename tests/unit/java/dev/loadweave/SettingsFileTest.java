package dev.loadweave;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsFileTest {
    @TempDir Path folder;
    private Path path;
    private SettingsFile file;

    @BeforeEach
    void open() {
        path = folder.resolve("config/loadweave.json");
        file = new SettingsFile(path);
    }

    @Test
    void missingFileTurnsEverythingOn() throws IOException {
        assertEquals(EnumSet.allOf(Feature.class), file.load());
    }

    @Test
    void everySwitchIsSaved() throws IOException {
        for (var feature : Feature.values()) {
            var others = EnumSet.complementOf(EnumSet.of(feature));
            file.write(others);
            assertEquals(others, file.load());
        }
        file.write(Set.of());
        assertTrue(file.load().isEmpty());
    }

    @Test
    void unknownKeysSurvive() throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, "{\"later\": 7, \"sidebarText\": false}");
        file.write(EnumSet.allOf(Feature.class));
        assertTrue(Files.readString(path).contains("\"later\": 7"));
    }

    @Test
    void damagedFileIsReportedAndKept() throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, "{\"sidebarText\": fal");
        assertThrows(IOException.class, file::load);
        assertThrows(IOException.class, () -> file.write(Set.of()));
        assertEquals("{\"sidebarText\": fal", Files.readString(path));
    }
}
