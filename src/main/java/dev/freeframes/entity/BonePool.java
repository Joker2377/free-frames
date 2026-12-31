package dev.freeframes.entity;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.TimeUnit;

final class BonePool {
    private static final int SMALLEST = 1 << 16;
    private static final int LARGEST = 1 << 20;
    private static final List<MeshBuffer> free = new ArrayList<>();
    private static List<MeshBuffer> used = new ArrayList<>();
    private static final long TRIM_NANOS = TimeUnit.SECONDS.toNanos(10);
    private static final Deque<Waiting> waiting = new ArrayDeque<>();

    private static int spare = Integer.MAX_VALUE;
    private static long trimmed = System.nanoTime();

    private BonePool() {}

    private record Waiting(MeshFence fence, List<MeshBuffer> buffers) {}

    static MeshBuffer acquire(int bytes) {
        MeshBuffer found = null;
        for (var buffer : free) if (buffer.gpu().size() >= bytes && (found == null || buffer.gpu().size() < found.gpu().size())) found = buffer;
        if (found != null) free.remove(found);
        else {
            int size = SMALLEST;
            while (size < bytes) size *= 2;
            found = new MeshBuffer(RenderSystem.getDevice().createBuffer(() -> "Free Frames bones", MeshBuffer.BONES, (long) Math.min(size, LARGEST)));
        }
        used.add(found);
        return found;
    }

    static void endFrame() {
        while (!waiting.isEmpty() && waiting.peek().fence.gpu().awaitCompletion(0)) {
            var done = waiting.remove();
            done.fence.gpu().close();
            free.addAll(done.buffers);
        }
        trim();
        if (used.isEmpty()) return;
        waiting.add(new Waiting(new MeshFence(RenderSystem.getDevice().createCommandEncoder().createFence()), used));
        used = new ArrayList<>();
    }

    private static void trim() {
        spare = Math.min(spare, free.size());
        long now = System.nanoTime();
        if (now - trimmed < TRIM_NANOS) return;
        var unneeded = free.subList(0, spare);
        unneeded.forEach(buffer -> buffer.gpu().close());
        unneeded.clear();
        trimmed = now;
        spare = free.size();
    }
}
