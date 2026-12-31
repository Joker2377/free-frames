package dev.freeframes.entity;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuFence;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.TimeUnit;

final class BonePool {
    private static final int SMALLEST = 1 << 16;
    private static final int LARGEST = 1 << 20;
    private static final int USAGE = GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER;
    private static final List<GpuBuffer> free = new ArrayList<>();
    private static List<GpuBuffer> used = new ArrayList<>();
    private static final long TRIM_NANOS = TimeUnit.SECONDS.toNanos(10);
    private static final Deque<Waiting> waiting = new ArrayDeque<>();

    private static int spare = Integer.MAX_VALUE;
    private static long trimmed = System.nanoTime();

    private BonePool() {}

    private record Waiting(GpuFence fence, List<GpuBuffer> buffers) {}

    static GpuBuffer acquire(int bytes) {
        GpuBuffer found = null;
        for (var buffer : free) if (buffer.size() >= bytes && (found == null || buffer.size() < found.size())) found = buffer;
        if (found != null) free.remove(found);
        else {
            int size = SMALLEST;
            while (size < bytes) size *= 2;
            found = RenderSystem.getDevice().createBuffer(() -> "Free Frames bones", USAGE, (long) Math.min(size, LARGEST));
        }
        used.add(found);
        return found;
    }

    static void endFrame() {
        while (!waiting.isEmpty() && waiting.peek().fence.awaitCompletion(0)) {
            var done = waiting.remove();
            done.fence.close();
            free.addAll(done.buffers);
        }
        trim();
        if (used.isEmpty()) return;
        waiting.add(new Waiting(RenderSystem.getDevice().createCommandEncoder().createFence(), used));
        used = new ArrayList<>();
    }

    private static void trim() {
        spare = Math.min(spare, free.size());
        long now = System.nanoTime();
        if (now - trimmed < TRIM_NANOS) return;
        var unneeded = free.subList(0, spare);
        unneeded.forEach(GpuBuffer::close);
        unneeded.clear();
        trimmed = now;
        spare = free.size();
    }
}
