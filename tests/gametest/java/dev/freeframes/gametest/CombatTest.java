package dev.freeframes.gametest;

import static dev.freeframes.gametest.Checks.PATIENCE;
import static dev.freeframes.gametest.Checks.check;
import static dev.freeframes.gametest.Checks.waitUntilIdle;

import com.mojang.authlib.GameProfile;
import dev.freeframes.Area;
import dev.freeframes.Preset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.Vec3;

public final class CombatTest implements FabricClientGameTest {
    private static final int PLAYERS = 40;
    private static final int TICKS = 400;
    private static final int UPDATE_INTERVAL = 2;
    private static final int AMBIENT_TICKS = 60;
    private static final List<String> ARENA = List.of(
        "execute at @a run fill ~-4 ~ ~5 ~4 ~3 ~5 stone", "execute at @a run fill ~5 ~ ~-4 ~5 ~3 ~4 glass",
        "execute at @a run fill ~-3 ~ ~-3 ~3 ~ ~-3 torch", "execute at @a run fill ~-7 ~ ~-7 ~-5 ~2 ~-5 glass",
        "execute at @a run setblock ~-6 ~1 ~-6 water", "execute at @a run fill ~-8 ~3 ~-8 ~8 ~3 ~-8 end_rod");
    private static final List<String> ONLY_TORCHES = List.of(
        "execute at @a run fill ~-8 ~ ~-8 ~8 ~4 ~8 air", "execute at @a run fill ~-8 ~ ~-8 ~8 ~ ~8 torch");

    private record Result(List<Long> motion, int blocked) {}

    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> client.options.renderDistance().set(3));
        Checks.use(context, Preset.MAXIMUM);
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender(PATIENCE);
            waitUntilIdle(context);
            for (var command : ARENA) world.getServer().runCommand(command);
            context.waitTicks(20);
            var on = play(context, Preset.MAXIMUM);
            var off = play(context, Preset.OFF);
            check(play(context, Preset.OFF).equals(off), "the script itself is not repeatable");
            check(off.blocked > 20 && off.blocked < off.motion.size() / 2, "the script rarely meets a wall: " + off.blocked);
            check(on.motion.equals(off.motion), "other players stand somewhere else, first at value " + firstDifference(on.motion, off.motion));
            var picked = context.computeOnClient(client -> lookAround(client, CombatTest::playAmbience));
            var expected = context.computeOnClient(client -> lookAround(client, CombatTest::playAmbienceLikeTheGame));
            check(context.computeOnClient(client -> lookAround(client, CombatTest::playAmbienceLikeTheGame)).equals(expected), "the ambient script itself is not repeatable");
            check(picked.equals(expected), "ambient effects differ, first at tick " + firstDifference(picked, expected));
            check(!Area.AMBIENT_PICKS.shared() && context.computeOnClient(client -> client.level.getRandom().getClass() == LegacyRandomSource.class),
                "the picks are left to the game, so nothing was compared");
            for (var command : ONLY_TORCHES) world.getServer().runCommand(command);
            context.waitTicks(20);
            var smoke = context.computeOnClient(client -> particles(client, CombatTest::playAmbience));
            var expectedSmoke = context.computeOnClient(client -> particles(client, CombatTest::playAmbienceLikeTheGame));
            check(expectedSmoke.stream().distinct().count() > 3, "the torches rarely burn: " + expectedSmoke);
            check(smoke.equals(expectedSmoke), "torches burn differently: " + smoke + " instead of " + expectedSmoke);
        } finally {
            Checks.use(context, Preset.MAXIMUM);
        }
        waitUntilIdle(context);
    }

    private static int firstDifference(List<Long> one, List<Long> two) {
        for (int i = 0; i < Math.min(one.size(), two.size()); i++) if (!one.get(i).equals(two.get(i))) return i;
        return Math.min(one.size(), two.size());
    }

    private static Result play(ClientGameTestContext context, Preset preset) {
        Checks.use(context, preset);
        return context.computeOnClient(client -> {
            var motion = new ArrayList<Long>();
            int blocked = fight(client, motion);
            return new Result(motion, blocked);
        });
    }

    private static int fight(Minecraft client, List<Long> record) {
        var random = new Random(5);
        var center = client.player.position();
        int blocked = 0;
        for (int number = 0; number < PLAYERS; number++) {
            var player = new RemotePlayer(client.level, new GameProfile(new UUID(1, number), "Fighter" + number));
            player.snapTo(center, 0, 0);
            var target = center;
            for (int tick = 0; tick < TICKS; tick++) {
                if (tick % UPDATE_INTERVAL == 0) {
                    target = target.add(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5);
                    if (target.distanceTo(center) > 6) target = center;
                    player.moveOrInterpolateTo(target, random.nextFloat() * 360, random.nextFloat() * 90);
                }
                if (random.nextInt(8) == 0) player.setPos(player.position().add(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5));
                if (random.nextInt(90) == 0) player.snapTo(center.add(random.nextInt(5), 0, random.nextInt(5)), 0, 0);
                if (!client.level.noCollision(player, player.getBoundingBox())) blocked++;
                player.setOldPosAndRot();
                player.tick();
                note(record, player.position());
                record.add(Double.doubleToLongBits(player.getBoundingBox().minX));
                record.add((long) Float.floatToIntBits(player.getYRot()) << 32 | Float.floatToIntBits(player.getXRot()) & 0xFFFFFFFFL);
                record.add((long) Float.floatToIntBits(player.walkAnimation.position()));
            }
        }
        return blocked;
    }

    private static void note(List<Long> record, Vec3 position) {
        record.add(Double.doubleToLongBits(position.x));
        record.add(Double.doubleToLongBits(position.y));
        record.add(Double.doubleToLongBits(position.z));
    }

    private static void playAmbience(ClientLevel level, int x, int y, int z) {
        level.animateTick(x, y, z);
    }

    private static void playAmbienceLikeTheGame(ClientLevel level, int x, int y, int z) {
        var random = RandomSource.create();
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 667; i++) {
            level.doAnimateTick(x, y, z, 16, random, null, pos);
            level.doAnimateTick(x, y, z, 32, random, null, pos);
        }
    }

    private interface Ambience {
        void play(ClientLevel level, int x, int y, int z);
    }

    private static List<Long> lookAround(Minecraft client, Ambience ambience) {
        var record = new ArrayList<Long>();
        var random = client.level.getRandom();
        for (int tick = 0; tick < AMBIENT_TICKS; tick++) {
            random.setSeed(tick);
            ambience.play(client.level, client.player.getBlockX() + tick, client.player.getBlockY(), client.player.getBlockZ());
            record.add(random.nextLong());
        }
        return record;
    }

    private static List<String> particles(Minecraft client, Ambience ambience) {
        var record = new ArrayList<String>();
        for (int tick = 0; tick < AMBIENT_TICKS; tick++) {
            client.particleEngine.clearParticles();
            client.level.getRandom().setSeed(tick);
            ambience.play(client.level, client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ());
            client.particleEngine.tick();
            record.add(client.particleEngine.countParticles());
        }
        client.particleEngine.clearParticles();
        return record;
    }
}
