package behaviour;

import com.google.gson.Gson;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class Effects {
    public static volatile boolean plain;
    public static long asked;
    private static final int CALLS = 3000;
    private static final int ROW = 35;
    private static final int HEIGHT = 206;
    private static final int KEEP_SHAPE = 2 | 16;
    private static final TreeMap<String, Integer> counts = new TreeMap<>();
    private static final TreeMap<String, Integer> drawn = new TreeMap<>();
    private static volatile boolean counting;

    private Effects() {}

    public static boolean count(String what) {
        if (!counting) return false;
        synchronized (counts) {
            counts.merge(what, 1, Integer::sum);
        }
        return true;
    }

    public static void taken(ModelFeatureRenderer.Submit<?> submit, boolean mesh) {
        drawn.merge((mesh ? "mesh " : "vanilla ") + submit.model().getClass().getName() + " " + submit.renderType().pipeline().getLocation(), 1, Integer::sum);
    }

    static void models() {
        drawn.forEach((what, count) -> System.out.println("PROBE drawn " + count + " " + what));
        drawn.clear();
    }

    static boolean counting() {
        return counting;
    }

    static void place(ServerLevel level) {
        int index = 0;
        for (var block : BuiltInRegistries.BLOCK) {
            var state = block.defaultBlockState();
            if (state.hasProperty(BlockStateProperties.LIT)) state = state.setValue(BlockStateProperties.LIT, true);
            var pos = new BlockPos(index % ROW - ROW / 2, HEIGHT + index / ROW / ROW * 2, index / ROW % ROW - ROW / 2);
            level.setBlock(pos, state, KEEP_SHAPE);
            index++;
        }
    }

    static void measure(Minecraft mc, String weather, boolean on) {
        counts.clear();
        plain = !on;
        asked = 0;
        mc.level.setRainLevel(weather.equals("rain") ? 1 : 0);
        counting = true;
        try {
            var at = mc.player.blockPosition();
            for (int i = 0; i < CALLS; i++) mc.level.animateTick(at.getX(), at.getY(), at.getZ());
        } finally {
            counting = false;
            plain = false;
        }
        System.out.println("PROBE effects " + weather + " " + (on ? "on" : "off") + " " + asked + " " + new Gson().toJson(counts));
    }
}
