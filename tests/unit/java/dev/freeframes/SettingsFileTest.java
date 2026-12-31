package dev.freeframes;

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
    private Path earlier;
    private SettingsFile file;

    @BeforeEach
    void open() {
        path = folder.resolve("config/freeframes.json");
        earlier = folder.resolve("config/loadweave.json");
        file = new SettingsFile(path, earlier);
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
    void choicesFromTheFormerNameAreKept() throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(earlier, "{\"sidebarText\": false}");
        assertEquals(EnumSet.complementOf(EnumSet.of(Feature.SIDEBAR)), file.load());
        file.write(Set.of());
        assertTrue(file.load().isEmpty());
        assertEquals("{\"sidebarText\": false}", Files.readString(earlier));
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
