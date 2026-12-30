import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import jdk.jfr.consumer.*;

class Profile {
    static final class Node {
        int java, nativ;
        final Map<String, Node> next = new HashMap<>();
        int total() { return java + nativ; }
    }

    static double min = 2;
    static int depth = 14;

    static String name(RecordedFrame f) {
        String type = f.getMethod().getType().getName();
        return type.substring(type.lastIndexOf('.') + 1) + "." + f.getMethod().getName();
    }

    static void print(Node node, String label, int level, int all) {
        if (100.0 * node.total() / all < min || level > depth) return;
        if (node.next.size() == 1 && node.next.values().iterator().next().total() == node.total()) {
            var only = node.next.entrySet().iterator().next();
            print(only.getValue(), only.getKey(), level, all);
            return;
        }
        System.out.printf(Locale.ROOT, "%s%5.1f%% (native %4.1f%%) %s%n", "  ".repeat(level), 100.0 * node.total() / all, 100.0 * node.nativ / all, label);
        node.next.entrySet().stream().sorted((a, b) -> b.getValue().total() - a.getValue().total())
            .forEach(e -> print(e.getValue(), e.getKey(), level + 1, all));
    }

    public static void main(String[] args) throws Exception {
        var run = Path.of(args[0]);
        if (args.length > 1) min = Double.parseDouble(args[1]);
        if (args.length > 2) depth = Integer.parseInt(args[2]);
        var phases = Map.of("1", "terrain", "3", "pvp", "7", "fly");
        Map<String, long[]> spans = new LinkedHashMap<>();
        for (var line : Files.readString(run.resolve("console.log")).lines().filter(l -> l.contains("PROBE ")).toList()) {
            var w = line.substring(line.indexOf("PROBE ")).split(" ");
            if (w[1].equals("phase") && phases.containsKey(w[2])) spans.put(phases.get(w[2]), new long[] {Long.parseLong(w[3]), 0});
            if (w[1].equals("end")) spans.get(w[2])[1] = Long.parseLong(w[3]);
        }
        Map<String, Node> roots = new LinkedHashMap<>();
        Map<String, Map<String, Integer>> leaves = new HashMap<>();
        Map<String, Map<String, Long>> memory = new HashMap<>();
        Map<String, double[]> pauses = new HashMap<>();
        for (var s : spans.keySet()) { roots.put(s, new Node()); leaves.put(s, new HashMap<>()); memory.put(s, new HashMap<>()); pauses.put(s, new double[3]); }
        try (var file = new RecordingFile(run.resolve("run.jfr"))) {
            while (file.hasMoreEvents()) {
                var e = file.readEvent();
                long at = e.getStartTime().toEpochMilli();
                var scene = spans.entrySet().stream().filter(s -> at >= s.getValue()[0] && at <= s.getValue()[1]).map(Map.Entry::getKey).findFirst().orElse(null);
                if (scene == null) continue;
                String kind = e.getEventType().getName();
                if (kind.equals("jdk.GCPhasePause")) {
                    double ms = e.getDuration().toNanos() / 1e6; var p = pauses.get(scene);
                    p[0]++; p[1] += ms; p[2] = Math.max(p[2], ms); continue;
                }
                boolean sample = kind.endsWith("Sample") && !kind.contains("Allocation");
                var thread = sample ? e.getThread("sampledThread") : e.getThread();
                if (thread == null || !"Render thread".equals(thread.getJavaName()) || e.getStackTrace() == null) continue;
                var frames = e.getStackTrace().getFrames();
                if (!sample) {
                    if (kind.contains("Allocation")) memory.get(scene).merge("bytes", e.getLong("weight"), Long::sum);
                    continue;
                }
                boolean nativ = kind.contains("Native");
                int top = frames.size() - 1;
                if (args.length > 3) {
                    while (top >= 0 && !name(frames.get(top)).equals(args[3])) top--;
                    if (top < 0) continue;
                }
                var node = roots.get(scene);
                if (nativ) node.nativ++; else node.java++;
                for (int i = top; i >= 0; i--) {
                    node = node.next.computeIfAbsent(name(frames.get(i)), k -> new Node());
                    if (nativ) node.nativ++; else node.java++;
                }
                leaves.get(scene).merge((nativ ? "native " : "") + name(frames.getFirst()), 1, Integer::sum);
            }
        }
        roots.forEach((scene, root) -> {
            double seconds = (spans.get(scene)[1] - spans.get(scene)[0]) / 1e3;
            var p = pauses.get(scene);
            System.out.printf(Locale.ROOT, "%n### %s: %d samples in %.1f s, %d native; GC pauses n=%.0f total=%.2f ms max=%.3f ms; allocation %.0f MB/s%n", scene, root.total(), seconds, root.nativ,
                p[0], p[1], p[2], memory.get(scene).getOrDefault("bytes", 0L) / 1e6 / seconds);
            print(root, "all", 0, root.total());
            System.out.println("top methods:");
            leaves.get(scene).entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(14)
                .forEach(l -> System.out.printf(Locale.ROOT, "  %5.1f%% %s%n", 100.0 * l.getValue() / root.total(), l.getKey()));
        });
    }
}
