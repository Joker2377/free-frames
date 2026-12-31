package turning;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;

public final class Turning {
    private static final long SECOND = 1_000_000_000L;
    private static final long SETTLE = 12 * SECOND;
    private static final long MEASURE = 12 * SECOND;
    private static final float DEGREES = 450;
    private static final long[] times = new long[200_000];
    private static int frames;
    private static long last;
    private static long started;
    private static Stage stage = Stage.LOADING;

    private enum Stage { LOADING, SETTLING, TURNING, DONE }

    private Turning() {}

    public static void frame(Minecraft client) throws Exception {
        long now = System.nanoTime();
        switch (stage) {
            case LOADING -> {
                if (client.player == null || client.getSingleplayerServer() == null || client.gui.overlay() != null || client.gui.screen() != null
                    || !client.player.connection.hasClientLoaded()) return;
                run(client, "base.txt");
                if (Boolean.getBoolean("turning.players")) run(client, "geared.txt");
                next(Stage.SETTLING, now);
            }
            case SETTLING -> {
                turn(client, 0);
                if (now - started > SETTLE) next(Stage.TURNING, now);
            }
            case TURNING -> {
                if (last != 0 && frames < times.length) times[frames++] = now - last;
                last = now;
                double done = Math.min(1, (now - started) / (double) MEASURE);
                turn(client, (float) (DEGREES * done * done * (3 - 2 * done)));
                if (now - started > MEASURE) {
                    report(client);
                    next(Stage.DONE, now);
                    client.stop();
                }
            }
            case DONE -> {}
        }
    }

    private static void next(Stage following, long now) {
        stage = following;
        started = now;
    }

    private static void turn(Minecraft client, float degrees) {
        client.player.setYRot(degrees);
        client.player.setXRot(12);
    }

    private static void run(Minecraft client, String file) throws Exception {
        var commands = Files.readAllLines(Path.of(System.getProperty("turning.scenes"), file));
        var server = client.getSingleplayerServer();
        server.execute(() -> {
            for (var command : commands) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
        });
    }

    private static void report(Minecraft client) {
        var sorted = Arrays.copyOf(times, frames);
        Arrays.sort(sorted);
        int slowest = Math.max(1, frames / 100);
        double average = frames * (double) SECOND / Arrays.stream(sorted).sum();
        double low = slowest * (double) SECOND / Arrays.stream(sorted, frames - slowest, frames).sum();
        System.out.printf(Locale.ROOT, "TURNING average=%.0f low=%.0f frames=%d entities=%d focused=%s%n", average, low, frames,
            client.level.getEntityCount(), client.isWindowActive());
    }
}
