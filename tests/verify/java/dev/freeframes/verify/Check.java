package dev.freeframes.verify;

import dev.freeframes.verify.mixin.SpriteInfo;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntList;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.regex.Pattern;
import net.minecraft.CrashReport;
import net.minecraft.ReportType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.Stitcher;
import net.minecraft.client.renderer.texture.StitcherException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.SupportType;

public final class Check {
    private static final Map<String, String> layouts = new ConcurrentSkipListMap<>();
    private static CompletableFuture<Void> pending;
    private static boolean busy;
    private static boolean done;
    public static volatile boolean record;

    public static void frame(Minecraft mc) throws Exception {
        if (busy || done || !mc.isGameLoadFinished() || mc.gui.overlay() != null ||
            !(mc.gui.screen() instanceof TitleScreen)) return;
        busy = true;
        try {
            if (pending == null) {
                long elapsed = ManagementFactory.getRuntimeMXBean().getUptime();
                System.out.println("FREEFRAMES_TITLE_MS " + elapsed);
                if ("sidebar".equals(System.getProperty("freeframes.test.mode"))) {
                    done = true;
                    ScoreTrial.run();
                    mc.stop();
                    return;
                }
                if ("startup".equals(System.getProperty("freeframes.test.mode"))) {
                    done = true;
                    System.out.println("FREEFRAMES_STARTUP_OK");
                    mc.stop();
                    return;
                }
                verifyReport();
                verifyStates();
                verifyStitcher();
                var repo = mc.getResourcePackRepository();
                repo.reload();
                for (int i = 0; i < 3; i++) if (!repo.addPack("file/fixture" + i + ".zip")) throw new AssertionError(i);
                for (var name : List.of("styled-folder", "styled.zip")) if (!repo.addPack("file/" + name)) throw new AssertionError(name);
                record = true;
                pending = mc.reloadResourcePacks();
                return;
            }
            if (!pending.isDone()) return;
            pending.join();
            record = false;
            String all = String.join("", layouts.values());
            int sprites = Boolean.getBoolean("freeframes.test.heavy") ? 6144 : 512;
            var selected = Pattern.compile("(?m)^lwcheck:block/check(\\d+)\\t").matcher(all);
            boolean[] present = new boolean[sprites];
            while (selected.find()) {
                int index = Integer.parseInt(selected.group(1));
                if (present[index]) throw new AssertionError("duplicate texture " + index);
                present[index] = true;
            }
            for (int i = 0; i < sprites; i++) if (!present[i]) throw new AssertionError("missing fixture texture " + i);
            Files.writeString(Path.of("atlas.tsv"), all);
            System.out.println("FREEFRAMES_LAYOUT_OK atlases=" + layouts.size() + " entries=" + (all.lines().count() - layouts.size()));
            listResources(mc.getResourceManager());
            verifyFonts(mc);
            done = true;
            System.out.println("FREEFRAMES_VERIFIED");
            mc.stop();
        } finally {
            busy = false;
        }
    }

    private static Object field(Class<?> type, Object object, String name) throws ReflectiveOperationException {
        var f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(object);
    }

    private static void listResources(ResourceManager manager) throws IOException {
        var rows = new StringBuilder();
        for (var root : List.of("font", "lang", "textures", "textures/block", "atlases", "styled", "styled/styled", "styledmore", "loose.txt", "probe", "none")) {
            for (var entry : new TreeMap<>(manager.listResourceStacks(root, key -> true)).entrySet()) {
                rows.append(root).append('\t').append(entry.getKey());
                for (var resource : entry.getValue()) {
                    try (var in = resource.open()) {
                        rows.append('\t').append(resource.sourcePackId()).append(' ').append(Arrays.hashCode(in.readAllBytes()));
                    }
                }
                rows.append('\n');
            }
        }
        for (var expected : List.of("styled:styled/order.txt", "styled:textures/block/movie.png", "snowy:textures/block/flake.png", "styled:textures/block/folder.png"))
            if (rows.indexOf(expected) < 0) throw new AssertionError("not listed " + expected);
        for (var hidden : List.of("blocked", "Upper", "never.txt")) if (rows.indexOf(hidden) >= 0) throw new AssertionError("listed " + hidden);
        Files.writeString(Path.of("resources.tsv"), rows);
        System.out.println("FREEFRAMES_LISTED entries=" + rows.chars().filter(c -> c == '\n').count());
    }

    private static void verifyFonts(Minecraft mc) throws Exception {
        var manager = (FontManager)field(Minecraft.class, mc, "fontManager");
        var unicode = mc.options.forceUnicodeFont();
        var japanese = mc.options.japaneseGlyphVariants();
        boolean originalU = unicode.get();
        boolean originalJ = japanese.get();
        byte[] original = fontData(mc, manager);
        try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of("fonts.bin"))))) {
            out.write(original);
            for (int flags = 0; flags < 4; flags++) {
                unicode.set((flags & 1) != 0);
                japanese.set((flags & 2) != 0);
                manager.updateOptions(mc.options);
                out.write(fontData(mc, manager));
            }
        } finally {
            unicode.set(originalU);
            japanese.set(originalJ);
            manager.updateOptions(mc.options);
        }
        if (!Arrays.equals(original, fontData(mc, manager)))
            throw new AssertionError("font selection differs from synchronous rebuild");
        System.out.println("FREEFRAMES_FONTS_OK");
    }

    @SuppressWarnings("unchecked")
    private static byte[] fontData(Minecraft mc, FontManager manager) throws Exception {
        var sets = (Map<Identifier, FontSet>)field(FontManager.class, manager, "fontSets");
        for (var id : List.of("lwcheck:check", "styled:hex", "styled:outline")) if (!sets.containsKey(Identifier.parse(id))) throw new AssertionError("fixture font " + id);
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(mc.font.width("語言 Aa日あ龍§k987§r§lW"));
            for (var text : List.of("Line 0123★✪\ue300\uf801\uf802\uf821", "Abcé石b", "\ue200\ue20f\ue210\ue2ff")) {
                for (var id : new TreeMap<>(sets).keySet()) {
                    out.writeFloat(mc.font.getSplitter().stringWidth(Component.literal(text).withStyle(style -> style.withFont(new FontDescription.Resource(id)))));
                }
            }
            for (var entry : new TreeMap<>(sets).entrySet()) {
                out.writeUTF(entry.getKey().toString());
                var set = entry.getValue();
                var providers = (List<?>)field(FontSet.class, set, "activeProviders");
                out.writeInt(providers.size());
                for (var provider : providers) out.writeUTF(provider.getClass().getName());
                var byWidth = (Int2ObjectMap<IntList>)field(FontSet.class, set, "glyphsByWidth");
                int[] widths = byWidth.keySet().toIntArray();
                Arrays.sort(widths);
                out.writeInt(widths.length);
                for (int width : widths) {
                    var chars = byWidth.get(width);
                    out.writeInt(width);
                    out.writeInt(chars.size());
                    for (int i = 0; i < chars.size(); i++) out.writeInt(chars.getInt(i));
                }
            }
        }
        return bytes.toByteArray();
    }

    private static void verifyReport() {
        try {
            throw new IllegalStateException("Free Frames isolated report");
        } catch (IllegalStateException expected) {
            String text = CrashReport.forThrowable(expected, "test diagnostic").getFriendlyReport(ReportType.CRASH);
            for (String key : new String[]{"Free Frames isolated report", "Operating System:", "Minecraft Version:",
                    "Java Version:", "Processor Vendor:", "Processor Name:", "CPUs:", "Graphics card #0 name:"}) {
                if (!text.contains(key)) throw new AssertionError("missing diagnostic: " + key);
            }
        }
        System.out.println("FREEFRAMES_REPORT_OK");
    }

    private static void verifyStates() throws IOException {
        int states = 0;
        int count = 0;
        var level = EmptyBlockGetter.INSTANCE;
        try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of("state-support.bin"))))) {
            for (var block : BuiltInRegistries.BLOCK) {
                for (var state : block.getStateDefinition().getPossibleStates()) {
                    states++;
                    out.writeUTF(state.toString());
                    for (var face : Direction.values()) {
                        for (var type : SupportType.values()) {
                            boolean expected = type.isSupporting(state, level, BlockPos.ZERO, face);
                            if (state.isFaceSturdy(level, BlockPos.ZERO, face, type) != expected) {
                                throw new AssertionError(state + " " + face + " " + type);
                            }
                            out.writeBoolean(expected);
                            count++;
                        }
                    }
                }
            }
        }
        if (states < 20000 || count != states * 18) throw new AssertionError("incomplete support coverage");
        System.out.println("FREEFRAMES_SHAPES_OK states=" + states + " checks=" + count);
    }

    public static void atlas(Identifier key, SpriteLoader.Preparations prep) {
        StringBuilder rows = new StringBuilder();
        rows.append(key).append('\t').append(prep.width()).append('\t').append(prep.height()).append('\t').append(prep.mipLevel()).append('\n');
        new TreeMap<>(prep.regions()).forEach((name, sprite) -> rows.append(name).append('\t')
            .append(sprite.getX()).append('\t').append(sprite.getY()).append('\t')
            .append(sprite.contents().width()).append('\t').append(sprite.contents().height()).append('\t')
            .append(((SpriteInfo)sprite).verify$padding()).append('\n'));
        if (layouts.putIfAbsent(key.toString(), rows.toString()) != null) throw new AssertionError("duplicate atlas " + key);
    }

    private record TestSprite(int width, int height, int index, Identifier name) implements Stitcher.Entry {}

    private static void verifyStitcher() throws IOException {
        var random = new Random(0x1963facdL);
        int failures = 0, partial = 0;
        int cases = 6000;
        try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of("stitch-order.bin"))))) {
            for (int test = 0; test < cases; test++) {
                int size = 256 << random.nextInt(7);
                var stitcher = new Stitcher<TestSprite>(size, size, random.nextInt(5), random.nextInt(5));
                int n = test % 50 == 0 ? 1200 : 1 + random.nextInt(145);
                for (int i = 0; i < n; i++) {
                    int w = switch (test % 5) {
                        case 0 -> 16;
                        case 1 -> 1 << random.nextInt(8);
                        case 2 -> 1 + random.nextInt(130);
                        case 3 -> i % 12 == 0 ? 250 : 12;
                        default -> i % 2 == 0 ? 3 : 129;
                    };
                    int h = (test % 5 == 4) ? 132 - w : test % 3 == 0 ? w : 1 + random.nextInt(100);
                    stitcher.registerSprite(new TestSprite(w, h, i, Identifier.fromNamespaceAndPath("verify", "s" + i)));
                }
                try {
                    stitcher.stitch();
                } catch (StitcherException full) {
                    failures++;
                    out.writeInt(-1);
                    continue;
                }
                out.writeInt(stitcher.getWidth());
                out.writeInt(stitcher.getHeight());
                int[] seen = {0};
                stitcher.gatherSprites((sprite, x, y, pad) -> {
                    seen[0]++;
                    try {
                        out.writeInt(sprite.index());
                        out.writeInt(x);
                        out.writeInt(y);
                        out.writeInt(pad);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
                if (seen[0] != n) partial++;
                out.writeInt(-2);
                out.writeInt(seen[0]);
            }
        }
        if (failures == 0 || failures == cases) throw new AssertionError("incomplete stitch coverage");
        System.out.println("FREEFRAMES_STITCH_OK cases=" + cases + " full=" + failures + " partial=" + partial);
    }
}
