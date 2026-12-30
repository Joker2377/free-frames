package behaviour;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;

public final class Seeds {
    private static final long FIRST = 0x9E3779B97F4A7C15L;
    private static volatile Thread server;
    private static long next;
    private static int batches;

    private Seeds() {}

    static void restart(Minecraft mc) {
        server = Thread.currentThread();
        next = FIRST ^ (long) ++batches << 32;
        Switches.<AtomicInteger>read(null, ServerLevel.class, "ENTITY_COUNTER").set(batches * 1_000_000);
        mc.getSingleplayerServer().overworld().getRandom().setSeed(FIRST);
    }

    public static Long next() {
        if (server == null || Effects.counting()) return null;
        if (Minecraft.getInstance().isSameThread()) return FIRST;
        return Thread.currentThread() == server ? (Long) (next += FIRST) : null;
    }
}
