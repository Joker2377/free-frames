package dev.freeframes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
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

    private static final class Narrowed extends ZipFile {
        private final PackDirectory index;
        private final List<String> answered = new ArrayList<>();
        private String namespace;
        private String path;

        Narrowed(Path file, String prefix) throws IOException {
            super(file.toFile());
            index = new PackDirectory(this, prefix);
        }

        @Override
        public Enumeration<? extends ZipEntry> entries() {
            var found = namespace == null ? null : index.lookup("assets", namespace, path);
            if (found == null) return super.entries();
            answered.add(namespace + ":" + path);
            return found;
        }
    }

    private static FilePackResources game(ZipFile zip, String prefix) throws ReflectiveOperationException {
        var access = Class.forName("net.minecraft.server.packs.FilePackResources$SharedZipFileAccess");
        Constructor<?> open = access.getDeclaredConstructor(java.io.File.class);
        open.setAccessible(true);
        var shared = open.newInstance(new java.io.File(zip.getName()));
        var file = access.getDeclaredField("zipFile");
        file.setAccessible(true);
        file.set(shared, zip);
        var make = FilePackResources.class.getDeclaredConstructor(PackLocationInfo.class, access, String.class);
        make.setAccessible(true);
        return make.newInstance(new PackLocationInfo("test", Component.empty(), PackSource.DEFAULT, Optional.empty()), shared, prefix);
    }

    private static List<String> listed(FilePackResources pack, String namespace, String path) throws IOException {
        var ids = new ArrayList<Identifier>();
        var contents = new ArrayList<IoSupplier<InputStream>>();
        pack.listResources(PackType.CLIENT_RESOURCES, namespace, path, (id, content) -> {
            ids.add(id);
            contents.add(content);
        });
        var found = new ArrayList<String>();
        for (int i = 0; i < ids.size(); i++) {
            try (var in = contents.get(i).get()) {
                found.add(ids.get(i) + " " + new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return found;
    }

    private Path write(List<String> names) throws IOException {
        var path = folder.resolve("odd.zip");
        try (var out = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(path)))) {
            for (var name : names) {
                out.putNextEntry(new ZipEntry(name));
                if (!name.endsWith("/")) out.write(name.getBytes(StandardCharsets.UTF_8));
            }
        }
        var bytes = new String(Files.readAllBytes(path), StandardCharsets.ISO_8859_1);
        Files.write(path, bytes.replace("textures/copy", "textures/same").getBytes(StandardCharsets.ISO_8859_1));
        return path;
    }

    private int agrees(List<String> names, String prefix, List<String> namespaces, List<String> queries) throws Exception {
        var path = write(names);
        try (var plain = new ZipFile(path.toFile()); var narrowed = new Narrowed(path, prefix)) {
            var expected = game(plain, prefix);
            var actual = game(narrowed, prefix);
            assertEquals(expected.getNamespaces(PackType.CLIENT_RESOURCES), actual.getNamespaces(PackType.CLIENT_RESOURCES));
            int found = 0;
            for (var namespace : namespaces) {
                for (var query : queries) {
                    narrowed.namespace = namespace;
                    narrowed.path = query;
                    var answer = listed(expected, namespace, query);
                    assertEquals(answer, listed(actual, namespace, query), namespace + ":" + query);
                    found += answer.size();
                }
            }
            assertEquals(names.size() <= 65_536, narrowed.answered.contains("a:textures"));
            return found;
        }
    }

    private static final List<String> ODD = List.of("assets/a/textures/", "assets/a/textures/same.png", "assets/b/textures/same.png", "assets/a/textures/copy.png",
        "assets/a/textures/block/deep/er/x.png", "assets/a/textures/Upper.png", "assets/A/textures/x.png", "assets/a/textures/石頭.png", "assets/a/textures//block/x.png",
        "assets/a/textures/../up.png", "assets/a/textures\\back.png", "assets/a//textures/x.png", "assets//a/textures/x.png", "/assets/a/textures/x.png",
        "assets/a/texturesque/x.png", "assets/a/textures", "assets/a/root.json", "assets/loose.png", "data/a/textures/x.png", "Assets/a/textures/x.png",
        "__MACOSX/assets/a/textures/._x.png", "Pack folder/assets/a/textures/x.png", "winter/assets/a/textures/x.png", "winter/assets/a/textures/same.png",
        "winter/snow/assets/a/textures/x.png", "winterly/assets/a/textures/x.png", "winter/assets/a/texts/t.txt");

    private static final List<String> NAMESPACES = List.of("a", "b", "A", "a/textures", "missing", "");
    private static final List<String> QUERIES = List.of("textures", "textures/block", "textures/same", "textures/same.png", "text", "texts", "", "/", "/textures",
        "textures/", "textures//block", "..", "root.json", "none");

    @Test
    void oddArchivesMatchTheGame() throws Exception {
        for (var prefix : List.of("", "winter", "winter/snow", "Pack folder", "nowhere")) {
            assertEquals(!prefix.equals("nowhere"), agrees(ODD, prefix, NAMESPACES, QUERIES) > 0, prefix);
        }
    }

    @Test
    void largeArchivesMatchTheGame() throws Exception {
        var names = Stream.concat(ODD.stream(), IntStream.range(0, 66_000).mapToObj(i -> "assets/filler/" + i % 90 + "/" + i)).toList();
        try (var zip = new ZipFile(write(names).toFile())) {
            assertEquals(names.size(), zip.size());
        }
        assertTrue(agrees(names, "", List.of("a"), List.of("textures", "texts")) > 0);
    }
}
