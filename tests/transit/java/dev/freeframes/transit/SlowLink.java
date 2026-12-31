package dev.freeframes.transit;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public final class SlowLink {
    private static final long BYTES_PER_SECOND = Long.getLong("freeframes.test.mbit", 8) * 1_000_000 / 8;

    private record Chunk(long due, byte[] data) {}

    private SlowLink() {}

    public static int open(InetAddress local, int target, long delayMillis) throws IOException {
        var listener = new ServerSocket(0, 50, local);
        start(() -> {
            while (true) {
                var client = listener.accept();
                var server = new Socket(local, target);
                client.setTcpNoDelay(true);
                server.setTcpNoDelay(true);
                forward(client, server, delayMillis);
                forward(server, client, delayMillis);
            }
        });
        return listener.getLocalPort();
    }

    private static void forward(Socket from, Socket to, long delayMillis) {
        var pending = new LinkedBlockingQueue<Chunk>();
        start(() -> {
            try (InputStream in = from.getInputStream()) {
                byte[] buffer = new byte[8192];
                long free = System.nanoTime();
                for (int size; (size = in.read(buffer)) >= 0; ) {
                    free = Math.max(free, System.nanoTime()) + size * TimeUnit.SECONDS.toNanos(1) / BYTES_PER_SECOND;
                    pending.add(new Chunk(free + TimeUnit.MILLISECONDS.toNanos(delayMillis), Arrays.copyOf(buffer, size)));
                }
            } finally {
                pending.add(new Chunk(System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(delayMillis), new byte[0]));
            }
        });
        start(() -> {
            try (to; OutputStream out = to.getOutputStream()) {
                for (Chunk chunk; (chunk = pending.take()).data.length > 0; ) {
                    TimeUnit.NANOSECONDS.sleep(chunk.due - System.nanoTime());
                    out.write(chunk.data);
                }
            }
        });
    }

    private interface Work {
        void run() throws Exception;
    }

    private static void start(Work work) {
        Thread.ofPlatform().daemon().start(() -> {
            try {
                work.run();
            } catch (IOException closed) {
            } catch (Exception failure) {
                throw new IllegalStateException(failure);
            }
        });
    }
}
