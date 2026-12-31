package dev.freeframes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PackDirectoryTest {
    private static final List<String> NAMES = List.of("pack.mcmeta", "assets/a/textures/", "assets/a/textures/z.png", "assets/a/textures/block/b.png",
        "assets/a/texts/t.txt", "assets/b/textures/c.png", "overlay/assets/a/textures/o.png", "assets/a/root.json");

    @TempDir Path folder;

    private ZipFile pack() throws IOException {
        var path = folder.resolve("pack.zip");
        try (var out = new ZipOutputStream(Files.newOutputStream(path))) {
            for (var name : NAMES) out.putNextEntry(new ZipEntry(name));
        }
        return new ZipFile(path.toFile());
    }

    private static List<String> names(PackDirectory index, String path) {
        return Collections.list(index.lookup("assets", "a", path)).stream().map(ZipEntry::getName).toList();
    }

    @Test
    void findsOneDirectoryInArchiveOrder() throws IOException {
        try (var zip = pack()) {
            var index = new PackDirectory(zip, "");
            assertEquals(List.of("assets/a/textures/z.png", "assets/a/textures/block/b.png"), names(index, "textures"));
            assertEquals(names(index, "textures"), names(index, "textures/block"));
            assertEquals(List.of(), names(index, "missing"));
        }
    }

    @Test
    void overlaysStaySeparate() throws IOException {
        try (var zip = pack()) {
            assertEquals(List.of("overlay/assets/a/textures/o.png"), names(new PackDirectory(zip, "overlay"), "textures"));
        }
    }

    @Test
    void unusualQueriesGoToTheGame() throws IOException {
        try (var zip = pack()) {
            var index = new PackDirectory(zip, "");
            assertNull(index.lookup("assets", "a", ""));
            assertNull(index.lookup("assets", "a", "/textures"));
            assertNull(index.lookup("assets", "a/b", "textures"));
        }
    }
}
