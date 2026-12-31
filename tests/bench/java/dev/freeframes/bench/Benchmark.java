package dev.freeframes.bench;

import dev.freeframes.bench.mixin.OverlayAccess;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;

public final class Benchmark {
    private static final int SAMPLES = 5;
    private static int iteration, idle;
    private static long start, ready;
    private static CompletableFuture<Void> result;
    private static boolean started, ended;

    public static void ready() {
        if (start != 0 && ready == 0) ready = System.nanoTime();
    }

    public static void frame(Minecraft mc) throws Exception {
        if (ended || !mc.isGameLoadFinished() || ((OverlayAccess)mc.gui).bench$actualOverlay() != null) return;
        long now = System.nanoTime();
        if (!started) {
            if (!(mc.gui.screen() instanceof TitleScreen)) return;
            boolean baseline = Boolean.getBoolean("freeframes.test.baseline");
            if (FabricLoader.getInstance().isModLoaded("freeframes") == baseline)
                throw new AssertionError("invalid benchmark environment");
            var repo = mc.getResourcePackRepository();
            repo.reload();
            for (int i = 0; i < 3; i++) {
                if (!repo.addPack("file/fixture" + i + ".zip")) throw new AssertionError("missing pack " + i);
            }
            started = true;
        }
        if (start != 0) {
            if (result == null || !result.isDone() || result.isCompletedExceptionally() || ready < start || ready > now)
                throw new AssertionError("invalid completion");
            try (var in = mc.getResourceManager().getResourceOrThrow(Identifier.fromNamespaceAndPath("lwcheck", "probe/order.txt")).open()) {
                if (!"layer-2".equals(new String(in.readAllBytes(), StandardCharsets.UTF_8))) throw new AssertionError("wrong priority");
            }
            System.out.println("FREEFRAMES_SAMPLE " + iteration + " work_us=" + ((ready - start) / 1000) + " overlay_us=" + ((now - start) / 1000));
            start = ready = 0;
            if (iteration++ == SAMPLES) {
                ended = true;
                System.out.println("FREEFRAMES_BENCH_OK");
                mc.stop();
            }
            return;
        }
        if (++idle >= 24) {
            idle = 0;
            start = System.nanoTime();
            result = mc.reloadResourcePacks();
        }
    }
}
