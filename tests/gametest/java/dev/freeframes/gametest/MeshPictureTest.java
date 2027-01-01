package dev.freeframes.gametest;

import static dev.freeframes.gametest.Checks.PATIENCE;
import static dev.freeframes.gametest.Checks.check;
import static dev.freeframes.gametest.Checks.waitUntilIdle;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.freeframes.Feature;
import dev.freeframes.Settings;
import dev.freeframes.entity.EntityMeshes;
import dev.freeframes.gametest.mixin.EntityMeshesAccess;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;

public final class MeshPictureTest implements FabricClientGameTest {
    private static final int DRAWN_FRAMES = 20;
    private static final int ATTEMPTS = 60;
    private static final int ROUNDING = 1;
    private static final int ROUNDED_PIXELS = 40;
    private static final int PIXELS_PER_STRAY = 33_333;
    private static final String SOFTWARE_RENDERER = "llvmpipe";
    private static final List<String> SCENE = List.of(
        "gamerule advance_time false",
        "time set noon",
        "execute at @a run summon item ~-1 ~1 ~3 {Item:{id:'minecraft:diamond_sword',components:{'minecraft:enchantment_glint_override':true}},NoGravity:1b,Age:-32768}",
        "execute at @a run summon item ~ ~1.6 ~3 {Item:{id:'minecraft:red_stained_glass'},NoGravity:1b,Age:-32768}",
        "execute at @a run summon creeper ~3 ~ ~5 {NoAI:1b,Glowing:1b}");

    @Override
    public void runTest(ClientGameTestContext context) {
        if (Settings.SYSTEM.unavailable(Feature.MESHES) != null) return;
        double speed = context.computeOnClient(client -> client.options.glintSpeed().get());
        context.runOnClient(client -> client.options.glintSpeed().set(0.0));
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender(PATIENCE);
            waitUntilIdle(context);
            for (var command : WorldTest.CROWD) world.getServer().runCommand(command);
            for (var command : SCENE) world.getServer().runCommand(command);
            context.waitTicks(DRAWN_FRAMES);
            world.getServer().runCommand("tick freeze");
            context.waitTicks(DRAWN_FRAMES);
            for (boolean improved : new boolean[] {false, true}) {
                context.runOnClient(client -> client.options.improvedTransparency().set(improved));
                context.waitTicks(DRAWN_FRAMES);
                compare(context, improved ? "improved-" : "plain-");
            }
        }
        context.runOnClient(client -> {
            client.options.improvedTransparency().set(false);
            client.options.glintSpeed().set(speed);
        });
        waitUntilIdle(context);
    }

    private static void compare(ClientGameTestContext context, String name) {
        var original = picture(context, name + "original", false);
        int restless = Integer.MAX_VALUE;
        for (int i = 0; i < ATTEMPTS && restless > 0; i++) {
            var next = picture(context, name + "original", false);
            restless = outside(original, next, original, 0);
            original = next;
        }
        check(restless == 0, name + "original never comes to rest, " + restless + " pixels");
        var meshed = picture(context, name + "meshed", true);
        var after = picture(context, name + "original-again", false);
        int rounded = outside(original, meshed, after, 0);
        int changed = outside(original, meshed, after, ROUNDING);
        boolean software = rendersInSoftware(context);
        boolean alike = changed == 0 || software && onlyStrays(original, meshed, after);
        System.out.println("Pixels of " + name + "meshed: " + changed + " differ, " + rounded + " by rounding");
        check(alike && (rounded <= ROUNDED_PIXELS || software || FabricLoader.getInstance().isModLoaded("sodium")), name + changed + " pixels differ with meshes, " + rounded + " by rounding");
    }

    private static boolean rendersInSoftware(ClientGameTestContext context) {
        return context.computeOnClient(_ -> RenderSystem.getDevice().getDeviceInfo().name().contains(SOFTWARE_RENDERER));
    }

    private static Path picture(ClientGameTestContext context, String name, boolean meshes) {
        context.runOnClient(_ -> EntityMeshesAccess.freeframes$failed(!meshes));
        context.waitTicks(DRAWN_FRAMES);
        check(context.computeOnClient(_ -> EntityMeshes.takesModels()) == meshes, "meshes are not " + (meshes ? "on" : "off"));
        check(!meshes || context.computeOnClient(_ -> !EntityMeshesAccess.freeframes$meshes().isEmpty()), "nothing is drawn from meshes");
        return context.takeScreenshot(name);
    }

    private static int outside(Path before, Path shown, Path after, int allowed) {
        int count = 0;
        for (var row : differences(before, shown, after, allowed)) for (boolean different : row) if (different) count++;
        return count;
    }

    private static boolean onlyStrays(Path before, Path shown, Path after) {
        var different = differences(before, shown, after, ROUNDING);
        int count = 0;
        for (int y = 0; y < different.length; y++) {
            for (int x = 0; x < different[y].length; x++) {
                if (!different[y][x]) continue;
                count++;
                if (x > 0 && y > 0 && different[y][x - 1] && different[y - 1][x] && different[y - 1][x - 1]) return false;
            }
        }
        return count <= different.length * different[0].length / PIXELS_PER_STRAY;
    }

    private static boolean[][] differences(Path before, Path shown, Path after, int allowed) {
        try (var first = read(before); var middle = read(shown); var last = read(after)) {
            var different = new boolean[middle.getHeight()][middle.getWidth()];
            for (int y = 0; y < middle.getHeight(); y++) {
                for (int x = 0; x < middle.getWidth(); x++) different[y][x] = !between(first.getPixel(x, y), middle.getPixel(x, y), last.getPixel(x, y), allowed);
            }
            return different;
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
    }

    private static NativeImage read(Path picture) throws IOException {
        try (var in = Files.newInputStream(picture)) {
            return NativeImage.read(in);
        }
    }

    private static boolean between(int before, int shown, int after, int allowed) {
        for (int shift = 0; shift < 24; shift += 8) {
            int one = before >> shift & 255, value = shown >> shift & 255, other = after >> shift & 255;
            if (value < Math.min(one, other) - allowed || value > Math.max(one, other) + allowed) return false;
        }
        return true;
    }
}
