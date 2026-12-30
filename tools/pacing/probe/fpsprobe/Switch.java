package fpsprobe;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.lwjgl.glfw.GLFW;

final class Switch {
    private record Step(String name, double seconds, Runnable start) {}
    private static final List<Step> steps = new ArrayList<>();
    private static int step = -1, frames;
    private static long start, last, worst;
    private static float pitch = 10;

    private static void command(Minecraft mc, String... lines) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> { for (var line : lines) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), line); });
    }

    private static void shot(Minecraft mc, String name) {
        steps.add(new Step("shot " + name, 1, () -> Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {})));
    }

    private static void horizon(Minecraft mc) {
        steps.add(new Step("noon", 3, () -> command(mc, "time set noon", "kill @e[type=!player]")));
        for (int height : new int[] {110, 300}) {
            steps.add(new Step("height " + height, 5, () -> command(mc, "tp @a 0.5 " + height + " 0.5")));
            for (int angle : new int[] {0, 20}) {
                steps.add(new Step("pitch " + angle, 1, () -> pitch = angle));
                shot(mc, "horizon-" + height + "-" + angle);
            }
        }
    }

    private static void plan(Minecraft mc) {
        if (Boolean.getBoolean("probe.horizon")) {
            horizon(mc);
            return;
        }
        long window = mc.getWindow().handle();
        for (var time : List.of("noon", "13000", "midnight")) {
            steps.add(new Step("time " + time, 4, () -> command(mc, "time set " + time)));
            shot(mc, "sky-" + time);
        }
        steps.add(new Step("uncapped", 4, () -> command(mc, "time set noon")));
        steps.add(new Step("vsync", 4, () -> mc.options.enableVsync().set(true)));
        steps.add(new Step("vsync off", 4, () -> mc.options.enableVsync().set(false)));
        steps.add(new Step("limit 60", 4, () -> mc.options.framerateLimit().set(60)));
        steps.add(new Step("limit off", 4, () -> mc.options.framerateLimit().set(260)));
        steps.add(new Step("fullscreen", 5, () -> mc.options.fullscreen().set(true)));
        steps.add(new Step("windowed", 5, () -> mc.options.fullscreen().set(false)));
        for (int i = 0; i < 6; i++) {
            int size = i;
            steps.add(new Step("resize " + i, 1, () -> GLFW.glfwSetWindowSize(window, 900 + size * 137, 500 + size * 71)));
        }
        steps.add(new Step("minimized", 3, () -> GLFW.glfwIconifyWindow(window)));
        steps.add(new Step("restored", 3, () -> GLFW.glfwRestoreWindow(window)));
        steps.add(new Step("reload", 12, () -> mc.reloadResourcePacks()));
        steps.add(new Step("nether", 8, () -> command(mc, "execute in minecraft:the_nether run tp @a 0 90 0")));
        steps.add(new Step("overworld", 8, () -> command(mc, "execute in minecraft:overworld run tp @a 0.5 110 0.5")));
    }

    static void frame(Minecraft mc) {
        long now = System.nanoTime();
        if (steps.isEmpty()) plan(mc);
        if (mc.player != null) { mc.player.setYRot(0); mc.player.setXRot(pitch); }
        if (last != 0) { frames++; worst = Math.max(worst, now - last); }
        last = now;
        if (step >= 0 && (now - start) / 1e9 < steps.get(step).seconds) return;
        if (step >= 0) System.out.printf(Locale.ROOT, "PROBE switch %s: %.0f fps, worst %.1f ms, %s%n", steps.get(step).name, frames * 1e9 / (now - start), worst / 1e6,
            mc.level == null ? "no level" : mc.level.dimension().identifier());
        if (++step == steps.size()) { System.out.println("PROBE done"); step = 0; Probe.phase = 9; mc.stop(); return; }
        start = now; frames = 0; worst = 0;
        steps.get(step).start.run();
    }
}
