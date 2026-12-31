package dev.freeframes.transit;

import dev.freeframes.loading.LoadingPages;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;

final class Soak {
    private enum Step { RELOAD, RELOADED, HOPPED, TITLE, OPENED }

    private static final int ROUNDS = Integer.getInteger("freeframes.test.rounds", 10);
    private static final int WARM_UP = ROUNDS / 2;
    private static final double ALLOWED_GROWTH = 1.15;
    private static final int GAME_KEEPS = 2;

    static int copies;
    private static final List<WeakReference<ClientLevel>> levels = new ArrayList<>();
    private static Step step = Step.RELOAD;
    private static int round;
    private static int settled;
    private static long warmHeap;

    private Soak() {}

    static void copied(int change) {
        copies += change;
    }

    static boolean tick(Minecraft mc) throws Exception {
        boolean ready = step == Step.TITLE ? mc.gui.screen() instanceof TitleScreen && Transit.clear(mc) && LoadingPages.idle()
            : Transit.ready(mc, Level.OVERWORLD) && (step != Step.HOPPED || Transit.hopped()) && LoadingPages.idle();
        settled = ready ? settled + 1 : 0;
        if (settled < 10) return false;
        settled = 0;
        Transit.progressed();
        switch (step) {
            case RELOAD -> {
                mc.reloadResourcePacks();
                step = Step.RELOADED;
            }
            case RELOADED -> {
                levels.add(new WeakReference<>(mc.level));
                Transit.hopTwice(mc);
                step = Step.HOPPED;
            }
            case HOPPED -> {
                levels.add(new WeakReference<>(mc.level));
                step = Step.TITLE;
                Transit.leave(mc);
            }
            case TITLE -> {
                if (measure()) return true;
                step = Step.OPENED;
                try (var saves = Files.list(Path.of("saves"))) {
                    String world = saves.filter(Files::isDirectory).findFirst().orElseThrow().getFileName().toString();
                    mc.createWorldOpenFlows().openWorld(world, () -> { throw new AssertionError("reopen cancelled"); });
                }
            }
            case OPENED -> step = Step.RELOAD;
        }
        return false;
    }

    private static boolean measure() throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            System.gc();
            Thread.sleep(100);
        }
        var runtime = Runtime.getRuntime();
        long heap = runtime.totalMemory() - runtime.freeMemory();
        long old = levels.stream().filter(level -> level.get() != null).count();
        System.out.printf("FREEFRAMES_ROUND %d heap=%dMB levels=%d copies=%d threads=%d%n",
            ++round, heap >> 20, old, copies, Thread.activeCount());
        Transit.check(copies == 0, copies + " copies of the window are still open");
        Transit.check(old <= GAME_KEEPS, old + " old worlds are still in memory");
        if (round == WARM_UP) warmHeap = heap;
        if (round < ROUNDS) return false;
        Transit.check(WARM_UP == 0 || heap < warmHeap * ALLOWED_GROWTH, "memory grew from " + warmHeap + " to " + heap);
        return true;
    }
}
