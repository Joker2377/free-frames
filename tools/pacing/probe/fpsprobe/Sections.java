package fpsprobe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.metrics.MetricCategory;

public final class Sections implements ProfilerFiller {
    public static final boolean ACTIVE = Boolean.getBoolean("probe.sections");
    public static final Sections INSTANCE = new Sections();
    private static final double SMALLEST = Double.parseDouble(System.getProperty("probe.smallest", "3"));

    private static final class Node {
        final Map<String, Node> inner = new LinkedHashMap<>();
        final long[] total = new long[2];
        final int[] visits = new int[2];
        Node outer;
        long started, pending;
        int entered;
    }

    private final List<Node> touched = new ArrayList<>();
    private final int[] frames = new int[2];
    private Node root = new Node();
    private Node now = root;
    private boolean running;

    private Sections() {}

    void clear() {
        root = new Node();
        now = root;
        touched.clear();
        frames[0] = frames[1] = 0;
        running = false;
    }

    public void begin() {
        now = root;
        touched.clear();
        running = Probe.phase == 3;
        root.started = System.nanoTime();
    }

    void finish(boolean ticked) {
        if (!running) return;
        running = false;
        int kind = ticked ? 1 : 0;
        frames[kind]++;
        root.total[kind] += System.nanoTime() - root.started;
        for (var node : touched) {
            node.total[kind] += node.pending;
            node.visits[kind] += node.entered;
            node.pending = node.entered = 0;
        }
    }

    void report() {
        if (!ACTIVE) return;
        System.out.printf(Locale.ROOT, "PROBE sections frames with a tick %d: %.1f us, others %d: %.1f us%n", frames[1], time(root, 1), frames[0], time(root, 0));
        print(root, 1);
    }

    private double time(Node node, int kind) {
        return node.total[kind] / 1e3 / Math.max(1, frames[kind]);
    }

    private double extra(Node node) {
        return time(node, 1) - time(node, 0);
    }

    private void print(Node node, int depth) {
        double known = 0;
        for (var inner : node.inner.values()) known += extra(inner);
        node.inner.entrySet().stream().sorted((a, b) -> Double.compare(extra(b.getValue()), extra(a.getValue()))).forEach(entry -> {
            var inner = entry.getValue();
            if (Math.abs(extra(inner)) < SMALLEST) return;
            System.out.printf(Locale.ROOT, "PROBE sections %s%+7.1f us (%.1f against %.1f) x%.1f %s%n", "  ".repeat(depth), extra(inner), time(inner, 1), time(inner, 0),
                (double) inner.visits[1] / Math.max(1, frames[1]), entry.getKey());
            print(inner, depth + 1);
        });
        if (!node.inner.isEmpty()) System.out.printf(Locale.ROOT, "PROBE sections %s%+7.1f us rest%n", "  ".repeat(depth), extra(node) - known);
    }

    @Override
    public void push(String name) {
        if (!running) return;
        var next = now.inner.get(name);
        if (next == null) {
            next = new Node();
            next.outer = now;
            now.inner.put(name, next);
        }
        now = next;
        if (next.entered++ == 0) touched.add(next);
        next.started = System.nanoTime();
    }

    @Override
    public void pop() {
        if (!running || now == root) return;
        now.pending += System.nanoTime() - now.started;
        now = now.outer;
    }

    @Override
    public void push(Supplier<String> name) {
        if (running) push(name.get());
    }

    @Override
    public void popPush(String name) {
        pop();
        push(name);
    }

    @Override
    public void popPush(Supplier<String> name) {
        pop();
        push(name);
    }

    @Override
    public void startTick() {}

    @Override
    public void endTick() {}

    @Override
    public void markForCharting(MetricCategory category) {}

    @Override
    public void incrementCounter(String name, int amount) {}

    @Override
    public void incrementCounter(Supplier<String> name, int amount) {}
}
