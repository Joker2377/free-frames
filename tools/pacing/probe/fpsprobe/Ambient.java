package fpsprobe;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

final class Ambient {
    private static final Random RANDOM = new Random(7);
    private static Object area;
    private static Method scan, has;
    private static long looked, skipped, effects, idle, ticks, wrong;

    static void tick(Minecraft mc) throws Exception {
        if (mc.level == null || mc.player == null) return;
        if (area == null) {
            var type = Class.forName("dev.loadweave.AmbientArea");
            area = type.getConstructor().newInstance();
            scan = type.getMethod("scan", Level.class, int.class, int.class, int.class);
            has = type.getMethod("hasEffect", int.class, int.class, int.class);
        }
        int px = mc.player.getBlockX(), py = mc.player.getBlockY(), pz = mc.player.getBlockZ();
        boolean any = (boolean) scan.invoke(area, mc.level, px, py, pz);
        ticks++;
        if (!any) idle++;
        for (int i = 0; i < 4000; i++) {
            var pos = new BlockPos(px + off(), py + off(), pz + off());
            looked++;
            var state = mc.level.getBlockState(pos);
            boolean own = state.getBlock().getClass().getMethod("animateTick", net.minecraft.world.level.block.state.BlockState.class, Level.class,
                BlockPos.class, net.minecraft.util.RandomSource.class).getDeclaringClass() != Block.class;
            boolean ambient = !state.isCollisionShapeFullBlock(mc.level, pos)
                && !((List<?>) mc.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_PARTICLES, pos)).isEmpty();
            boolean effect = own || ambient || !mc.level.getFluidState(pos).isEmpty();
            if (effect) effects++;
            if (any && (boolean) has.invoke(area, pos.getX(), pos.getY(), pos.getZ())) continue;
            skipped++;
            if (effect && wrong++ < 5) System.out.println("PROBE ambient WRONG " + state + " at " + pos + " own=" + own + " biome=" + ambient);
        }
        if (ticks % 200 == 0) report(mc);
        if (ticks % 10 == 0) {
            String block = List.of("torch", "water", "stone", "air", "campfire", "oak_leaves").get(RANDOM.nextInt(6));
            String line = "execute in " + mc.level.dimension().identifier() + " run setblock " + (px + off()) + " " + (py + off()) + " " + (pz + off()) + " " + block;
            var server = mc.getSingleplayerServer();
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), line));
        }
    }

    private static int off() { return RANDOM.nextInt(32) - RANDOM.nextInt(32); }

    private static void report(Minecraft mc) {
        System.out.printf("PROBE ambient ticks=%d idle=%d looked=%d effects=%d skipped=%.1f%% wrong=%d %s y=%d%n", ticks, idle, looked, effects,
            100.0 * skipped / looked, wrong, mc.level.dimension().identifier(), mc.player.getBlockY());
    }
}
