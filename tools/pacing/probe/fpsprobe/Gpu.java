package fpsprobe;
import com.mojang.blaze3d.systems.GpuQueryPool;
import com.mojang.blaze3d.vulkan.VulkanCommandEncoder;
import com.mojang.blaze3d.vulkan.VulkanDevice;
import com.mojang.blaze3d.vulkan.VulkanQueryPool;
import java.util.*;

public final class Gpu {
    private static final boolean ON = Boolean.getBoolean("probe.gpu");
    private static final int SIZE = 512;
    private record Sample(GpuQueryPool pool, List<String> labels, int frame) {}
    private static final ArrayDeque<Sample> pending = new ArrayDeque<>();
    private static final Map<String, double[]> total = new HashMap<>();
    private static final Map<String, double[]> spans = new TreeMap<>();
    private static int previousFrame;
    private static long previousEnd;
    private static Sample current;
    private static int frame, sampled;
    private static double whole;

    public static void begin(VulkanCommandEncoder encoder, String label) {
        if (current == null || current.labels.size() * 2 + 2 > SIZE) return;
        encoder.writeTimestamp(current.pool, current.labels.size() * 2);
        current.labels.add(label);
    }

    public static void end(VulkanCommandEncoder encoder) {
        if (current != null && !current.labels.isEmpty()) encoder.writeTimestamp(current.pool, current.labels.size() * 2 - 1);
    }

    public static void mark(VulkanCommandEncoder encoder, String label) {
        if (current == null) return;
        begin(encoder, label);
        end(encoder);
    }

    public static void submitted(VulkanCommandEncoder encoder, VulkanDevice device) {
        if (!ON) return;
        frame++;
        if (current != null) { pending.add(current); current = null; }
        while (!pending.isEmpty() && frame - pending.peek().frame > 6) read(pending.poll());
        if (Probe.rec && frame % 8 < 2) {
            current = new Sample(new VulkanQueryPool(device, SIZE), new ArrayList<>(), frame);
            mark(encoder, "@start");
        }
    }

    private static void read(Sample s) {
        int n = s.labels.size();
        if (n > 0) {
            OptionalLong[] t = s.pool.getValues(0, n * 2);
            if (Arrays.stream(t).allMatch(OptionalLong::isPresent)) {
                sampled++;
                timeline(s, t);
                whole += (t[n * 2 - 1].getAsLong() - t[0].getAsLong()) / 1e6;
                for (int i = 0; i < n; i++) {
                    if (s.labels.get(i).startsWith("@")) continue;
                    double[] v = total.computeIfAbsent(s.labels.get(i), k -> new double[2]);
                    v[0] += (t[i * 2 + 1].getAsLong() - t[i * 2].getAsLong()) / 1e6;
                    v[1]++;
                }
            }
        }
        s.pool.close();
    }

    private static void timeline(Sample s, OptionalLong[] t) {
        long blit = 0, last = 0, end = 0, start = t[0].getAsLong();
        for (int i = 0; i < s.labels.size(); i++) {
            long at = t[i * 2 + 1].getAsLong();
            switch (s.labels.get(i)) {
                case "@blit" -> blit = at;
                case "@end" -> end = at;
                default -> { if (blit == 0) last = at; }
            }
        }
        if (blit == 0 || end == 0) return;
        span("1 start to last pass", last - start);
        span("2 last pass to blit", blit - last);
        span("3 blit and image wait", end - blit);
        if (s.frame == previousFrame + 1) span("4 idle before frame", start - previousEnd);
        previousFrame = s.frame;
        previousEnd = end;
    }

    private static void span(String name, long ns) {
        double[] v = spans.computeIfAbsent(name, k -> new double[3]);
        v[0] += ns / 1e6; v[1]++; v[2] = Math.max(v[2], ns / 1e6);
    }

    public static void report(String scene) {
        if (!ON || sampled == 0) return;
        System.out.printf(Locale.ROOT, "PROBE gpu %s frame=%.3fms samples=%d%n", scene, whole / sampled, sampled);
        total.entrySet().stream().sorted((a, b) -> Double.compare(b.getValue()[0], a.getValue()[0])).limit(16)
            .forEach(e -> System.out.printf(Locale.ROOT, "PROBE gpu %s   %.4fms x%.1f %s%n", scene, e.getValue()[0] / sampled, e.getValue()[1] / sampled, e.getKey()));
        spans.forEach((k, v) -> System.out.printf(Locale.ROOT, "PROBE gpu %s span %s mean=%.3fms max=%.2f%n", scene, k, v[0] / v[1], v[2]));
        spans.clear(); total.clear(); sampled = 0; whole = 0;
    }
}
