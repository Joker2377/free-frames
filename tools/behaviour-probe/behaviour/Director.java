package behaviour;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

public final class Director {
    private record Step(double seconds, BooleanSupplier ready, Runnable action) {}

    private static final String WORLD = "fps";
    private static final int SHOTS = 3;
    private static final double SETTLE = 0.45;
    private static final float[][] VIEWS = {{0, 12}, {120, 5}, {240, 35}};
    private static final Path SCENES = Path.of(System.getProperty("probe.dir"));
    private static final boolean SHADERS = Boolean.getBoolean("behaviour.shaders");
    private static final boolean FORCED = Boolean.getBoolean("behaviour.forced");
    private static final ArrayDeque<Step> steps = new ArrayDeque<>();
    private static final long BEGAN = System.nanoTime();
    private static long since;
    private static boolean started, stopped, inventory;
    private static float yaw, pitch;
    private static int changes;

    private Director() {}

    public static void frame(Minecraft mc) {
        try {
            advance(mc);
        } catch (Throwable failure) {
            System.out.println("PROBE broken " + failure);
            failure.printStackTrace();
            System.exit(1);
        }
    }

    private static void advance(Minecraft mc) {
        long now = System.nanoTime();
        if (stopped) return;
        if (FORCED) Switches.force();
        if (!started) {
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.gui.overlay() != null
                || !mc.player.connection.hasClientLoaded()) {
                if (since == 0) since = now;
                if (now - since > 10e9) {
                    since = now;
                    System.out.printf("PROBE waiting %.0f %s%n", (now - BEGAN) / 1e9, name(mc.gui.screen()));
                    if (mc.level == null && mc.gui.overlay() == null) enter(mc, mc.gui.screen());
                }
                return;
            }
            started = true;
            since = now;
            if (mc.gui.screen() != null) System.out.println("PROBE closed " + name(mc.gui.screen()));
            System.out.printf("PROBE start %.0f%n", (now - BEGAN) / 1e9);
            script(mc);
        }
        if (inventory != mc.gui.screen() instanceof InventoryScreen) mc.gui.setScreen(inventory ? new InventoryScreen(mc.player) : null);
        else if (!inventory && mc.gui.screen() != null) mc.gui.setScreen(null);
        look(mc);
        Switches.frame();
        var step = steps.peek();
        if (now - since < step.seconds * 1e9 || !step.ready.getAsBoolean()) return;
        steps.remove();
        step.action.run();
        since = System.nanoTime();
    }

    private static void enter(Minecraft mc, Screen screen) {
        if (screen instanceof TitleScreen) mc.createWorldOpenFlows().openWorld(WORLD, () -> {});
        else if (screen != null && !screen.getClass().getName().startsWith("net.minecraft.")) screen.onClose();
    }

    private static void look(Minecraft mc) {
        var player = mc.player;
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yRotO = yaw;
        player.xRotO = pitch;
        player.setYHeadRot(yaw);
        player.yHeadRotO = yaw;
        player.setYBodyRot(yaw);
        player.yBodyRotO = yaw;
    }

    private static String name(Screen screen) {
        return screen == null ? "none" : screen.getClass().getName();
    }

    private static void then(double seconds, Runnable action) {
        steps.add(new Step(seconds, () -> true, action));
    }

    private static void script(Minecraft mc) {
        then(0, () -> run(mc, "base.txt"));
        then(0, () -> commands(mc, List.of("gamerule show_advancement_messages false", "gamerule mob_drops false", "gamerule entity_drops false", "tick freeze")));
        then(3, () -> run(mc, "mobs.txt"));
        settle(mc);
        for (int i = 0; i < VIEWS.length; i++) view(mc, "mobs" + i, VIEWS[i], false, false);
        if (SHADERS) {
            then(0, () -> Switches.report("with-shaders"));
            then(0, Director::disableShaders);
            then(3, () -> Switches.report("without-shaders"));
            for (int i = 0; i < VIEWS.length; i++) view(mc, "plain" + i, VIEWS[i], false, false);
        }
        if (Guests.any()) {
            then(0, () -> commands(mc, Guests.commands()));
            then(0.5, () -> commands(mc, List.of("tick step 20")));
            then(1.5, () -> {});
            view(mc, "guests", new float[] {180, -8}, false, false);
        }
        then(0, () -> commands(mc, List.of("kill @e[type=!player]", "tick step 100", "gamemode survival @a",
            "item replace entity @a armor.head with diamond_helmet", "item replace entity @a armor.chest with elytra",
            "item replace entity @a armor.legs with iron_leggings[enchantments={protection:1}]", "item replace entity @a armor.feet with golden_boots",
            "item replace entity @a weapon.mainhand with diamond_sword", "item replace entity @a weapon.offhand with shield")));
        then(5.5, mc::reloadResourcePacks);
        steps.add(new Step(1.5, () -> mc.gui.overlay() == null, () -> run(mc, "states.txt")));
        settle(mc);
        for (int i = 0; i < VIEWS.length; i++) view(mc, "players" + i, VIEWS[i], false, false);
        view(mc, "self", new float[] {30, 10}, true, false);
        view(mc, "inventory", new float[] {30, 10}, false, true);
        then(0, () -> Switches.report("end"));
        then(0, () -> mc.getSingleplayerServer().execute(() -> Effects.place(mc.getSingleplayerServer().overworld())));
        for (var weather : List.of("clear", "rain")) {
            for (int i = 0; i < 4; i++) {
                boolean on = i % 2 == 1;
                then(i == 0 ? 1.5 : 0, () -> Effects.measure(mc, weather, on));
            }
        }
        then(0, () -> commands(mc, List.of("weather clear", "gamemode spectator @a", "tp @a 0.5 224 0.5")));
        then(1, () -> mc.level.setRainLevel(0));
        then(4, () -> {});
        view(mc, "blocks", new float[] {0, 85}, false, false);
        then(0, Facts::support);
        then(0, () -> Styling.fonts(mc));
        styling(mc, "before");
        then(0, () -> Facts.chooseLanguage(mc));
        steps.add(new Step(4, () -> mc.gui.overlay() == null, () -> Facts.language(mc)));
        then(0, Styling::listeners);
        styling(mc, "after");
        then(0.5, () -> {
            System.out.println("PROBE done");
            stopped = true;
            mc.stop();
        });
    }

    private static void styling(Minecraft mc, String when) {
        then(0, () -> Styling.atlases(mc, when));
        then(0, () -> Styling.resources(mc, when));
        then(0, () -> Styling.texts(mc, when));
        then(0, () -> Styling.menus(mc, when));
    }

    private static void settle(Minecraft mc) {
        then(0.5, () -> {
            mc.options.glintSpeed().set(0.0);
            commands(mc, List.of("tick step 50"));
        });
        then(3.5, () -> commands(mc, List.of("execute as @e[tag=hurt] run damage @s 1")));
        then(1, mc.particleEngine::clearParticles);
    }

    private static void view(Minecraft mc, String name, float[] angles, boolean third, boolean screen) {
        steps.add(new Step(0.2, () -> !mc.getSingleplayerServer().tickRateManager().isSteppingForward() && !mc.level.tickRateManager().isSteppingForward(), () -> {}));
        then(0, () -> {
            yaw = angles[0];
            pitch = angles[1];
            inventory = screen;
            mc.options.setCameraType(third ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
            mc.particleEngine.clearParticles();
            mc.gui.toastManager().clear();
            Switches.set(true);
        });
        then(0.2, () -> commands(mc, List.of("scoreboard players set Line_3 side " + (100 + ++changes))));
        then(0.2, mc.particleEngine::clearParticles);
        for (int i = 0; i < SHOTS * 2; i++) {
            boolean on = i % 2 == 0;
            String file = name + "-" + (on ? "on" : "off") + i / 2 + ".png";
            then(SETTLE, () -> {
                Screenshot.grab(mc.gameDirectory, file, mc.gameRenderer.mainRenderTarget(), 1, message -> {});
                Switches.set(!on);
                mc.particleEngine.clearParticles();
            });
        }
    }

    private static void disableShaders() {
        try {
            var api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var config = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
            Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void run(Minecraft mc, String scene) {
        try {
            commands(mc, Files.readAllLines(SCENES.resolve(scene)).stream().filter(line -> !line.startsWith("summon bat ")).toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void commands(Minecraft mc, List<String> lines) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            Seeds.restart(mc);
            lines.forEach(line -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), line));
        });
    }
}
