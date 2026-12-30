package clicktest;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFWNativeWin32;

public final class Clicks {
    private static final int[][] PATTERNS = {{6, 60}, {8, 60}, {10, 50}, {12, 65}, {15, 40}, {20, 25}};
    private static final double SECONDS = 5;
    private static final int DOWN = 0x201, UP = 0x202;

    public static final AtomicInteger arrived = new AtomicInteger(), counted = new AtomicInteger(), tried = new AtomicInteger(),
        blocked = new AtomicInteger(), swung = new AtomicInteger(), air = new AtomicInteger();
    private static boolean started;

    private Clicks() {}

    public static void tick(Minecraft client) throws ReflectiveOperationException {
        if (started || client.player == null) return;
        var phase = Class.forName("fpsprobe.Probe").getDeclaredField("phase");
        phase.setAccessible(true);
        if (phase.getInt(null) != 3) return;
        started = true;
        var server = client.getSingleplayerServer();
        for (var command : new String[] {"setblock 0 250 0 barrier", "tp @a 0.5 251 0.5", "gamemode survival @a"}) {
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
        }
        long window = GLFWNativeWin32.glfwGetWin32Window(client.getWindow().handle());
        var thread = new Thread(() -> run(window), "click test");
        thread.setDaemon(true);
        thread.start();
    }

    private static void run(long window) {
        try {
            MethodHandle post = Linker.nativeLinker().downcallHandle(
                SymbolLookup.libraryLookup("user32", Arena.global()).findOrThrow("PostMessageW"),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG));
            Thread.sleep(1500);
            var random = new Random(1);
            for (int[] pattern : PATTERNS) {
                for (var count : new AtomicInteger[] {arrived, counted, tried, blocked, swung, air}) count.set(0);
                int sent = 0;
                long next = System.nanoTime(), end = next + (long) (SECONDS * 1e9);
                while (next < end) {
                    double uneven = 0.85 + 0.3 * random.nextDouble();
                    until(next);
                    int ignored = (int) post.invokeExact(window, DOWN, 1L, 0x00640064L);
                    sent++;
                    until(next + (long) (pattern[1] * 1e6 * uneven));
                    ignored = (int) post.invokeExact(window, UP, 0L, 0x00640064L);
                    next += (long) (1e9 / pattern[0] * uneven);
                }
                Thread.sleep(700);
                System.out.printf("CLICKS cps=%d hold=%d sent=%d arrived=%d counted=%d tried=%d missTime=%d swung=%d air=%d%n",
                    pattern[0], pattern[1], sent, arrived.get(), counted.get(), tried.get(), blocked.get(), swung.get(), air.get());
            }
            System.out.println("CLICKS done");
        } catch (Throwable failure) {
            failure.printStackTrace();
        }
    }

    private static void until(long time) {
        for (long left; (left = time - System.nanoTime()) > 0; ) {
            if (left > 2_000_000) LockSupport.parkNanos(left - 2_000_000);
            else Thread.onSpinWait();
        }
    }
}
