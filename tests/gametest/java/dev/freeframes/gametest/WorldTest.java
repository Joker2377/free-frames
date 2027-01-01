package dev.freeframes.gametest;

import static dev.freeframes.gametest.Checks.PATIENCE;
import static dev.freeframes.gametest.Checks.check;
import static dev.freeframes.gametest.Checks.waitUntilIdle;

import dev.freeframes.Preset;
import dev.freeframes.loading.LoadingPages;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.world.level.Level;

public final class WorldTest implements FabricClientGameTest {
    static final List<String> CROWD = List.of(
        "execute as @a at @s run tp @s ~ ~ ~ 0 0",
        "execute at @a run summon zombie ~-2 ~ ~4 {NoAI:1b,PersistenceRequired:1b,equipment:{"
            + "head:{id:'minecraft:diamond_helmet',components:{'minecraft:enchantment_glint_override':true}},"
            + "chest:{id:'minecraft:iron_chestplate',components:{'minecraft:trim':{material:'minecraft:gold',pattern:'minecraft:coast'}}},"
            + "mainhand:{id:'minecraft:diamond_sword',components:{'minecraft:enchantment_glint_override':true}},offhand:{id:'minecraft:shield'}}}",
        "execute at @a run summon sheep ~ ~ ~4 {NoAI:1b}",
        "execute at @a run summon slime ~2 ~ ~5 {NoAI:1b,Size:1}",
        "execute at @a run summon item ~1 ~1 ~3 {Item:{id:'minecraft:golden_apple'},NoGravity:1b,Age:-32768}",
        "execute at @a run setblock ~-1 ~ ~3 chest");

    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> client.options.renderDistance().set(3));
        for (var preset : new Preset[] {Preset.MAXIMUM, Preset.OFF}) {
            Checks.use(context, preset);
            visit(context, preset == Preset.MAXIMUM);
        }
        Checks.use(context, Preset.MAXIMUM);
    }

    private static void visit(ClientGameTestContext context, boolean enabled) {
        String name = enabled ? "on-" : "off-";
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender(PATIENCE);
            waitUntilIdle(context);
            context.takeScreenshot(name + "world");
            for (var command : CROWD) world.getServer().runCommand(command);
            context.waitTicks(20);
            context.takeScreenshot(name + "crowd");

            world.getServer().runCommand("kill @a");
            context.waitForScreen(DeathScreen.class);
            waitUntilIdle(context);
            context.runOnClient(client -> client.player.respawn());
            watch(context, client -> client.player.isAlive() && client.gui.screen() == null, client ->
                check(LoadingPages.idle() && !(client.gui.screen() instanceof LevelLoadingScreen && LoadingPages.unified()), "respawn not left to the game"));

            world.getServer().runCommand("gamemode creative @a");
            world.getServer().runCommand("execute in minecraft:the_nether run tp @a 0 90 0");
            boolean[] faded = {false};
            watch(context, client -> client.level.dimension() == Level.NETHER && client.gui.screen() == null, _ -> faded[0] |= !LoadingPages.idle());
            check(faded[0] == enabled, enabled ? "no transition to the Nether" : "transition although it is off");
            world.getConnection().waitForChunksRender(PATIENCE);
            waitUntilIdle(context);
            context.takeScreenshot(name + "nether");
        }
        waitUntilIdle(context);
    }

    private static void watch(ClientGameTestContext context, Predicate<Minecraft> done, java.util.function.Consumer<Minecraft> each) {
        context.waitFor(client -> {
            each.accept(client);
            return done.test(client);
        }, PATIENCE);
    }
}
