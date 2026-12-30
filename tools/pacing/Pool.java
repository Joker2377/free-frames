import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import jdk.jfr.consumer.*;

class Pool {
    static final class Node {
        int count;
        final Map<String, Node> next = new HashMap<>();
    }

    static String name(RecordedFrame f) {
        String type = f.getMethod().getType().getName();
        return type.substring(type.lastIndexOf('.') + 1) + "." + f.getMethod().getName();
    }

    static void print(Node node, String label, int level, int all, double min) {
        if (100.0 * node.count / all < min || level > 40) return;
        if (node.next.size() == 1 && node.next.values().iterator().next().count == node.count) {
            var only = node.next.entrySet().iterator().next();
            print(only.getValue(), only.getKey(), level, all, min);
            return;
        }
        System.out.printf(Locale.ROOT, "%s%5.1f%% %s%n", " ".repeat(level), 100.0 * node.count / all, label);
        node.next.entrySet().stream().sorted((a, b) -> b.getValue().count - a.getValue().count)
            .forEach(e -> print(e.getValue(), e.getKey(), level + 1, all, min));
    }

    static void top(String title, Map<String, Integer> counts, int limit, int all) {
        System.out.println("-- " + title);
        counts.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(limit)
            .forEach(e -> System.out.printf(Locale.ROOT, "%5.1f%% %s%n", 100.0 * e.getValue() / all, e.getKey()));
    }

    public static void main(String[] args) throws Exception {
        var root = new Node();
        var inclusive = new HashMap<String, Integer>();
        var self = new HashMap<String, Integer>();
        for (var arg : Arrays.asList(args).subList(2, args.length)) {
            var run = Path.of(arg);
            long start = 0, end = 0;
            for (var line : Files.readAllLines(run.resolve("console.log"), StandardCharsets.ISO_8859_1)) {
                int at = line.indexOf("PROBE ");
                if (at < 0) continue;
                var words = line.substring(at).split(" ");
                if (words[1].equals("phase") && words[2].equals("3")) start = Long.parseLong(words[3]);
                if (words[1].equals("end") && words[2].equals("pvp")) end = Long.parseLong(words[3]);
            }
            int before = root.count;
            try (var file = new RecordingFile(run.resolve("run.jfr"))) {
                while (file.hasMoreEvents()) {
                    var event = file.readEvent();
                    var kind = event.getEventType().getName();
                    if (!kind.equals("jdk.ExecutionSample") && !kind.equals("jdk.NativeMethodSample")) continue;
                    long time = event.getStartTime().toEpochMilli();
                    if (time < start || time > end || event.getStackTrace() == null) continue;
                    var thread = event.getThread("sampledThread");
                    if (thread == null || !"Render thread".equals(thread.getJavaName())) continue;
                    var frames = event.getStackTrace().getFrames();
                    int top = frames.size() - 1;
                    while (top >= 0 && !name(frames.get(top)).equals(args[0])) top--;
                    if (top < 0) continue;
                    var node = root;
                    node.count++;
                    var seen = new HashSet<String>();
                    for (int i = top; i >= 0; i--) {
                        var method = name(frames.get(i));
                        if (seen.add(method)) inclusive.merge(method, 1, Integer::sum);
                        node = node.next.computeIfAbsent(method, m -> new Node());
                        node.count++;
                    }
                    self.merge(name(frames.get(0)), 1, Integer::sum);
                }
            }
            System.out.println(run.getFileName() + " " + (root.count - before) + " samples");
        }
        if (root.count == 0) return;
        print(root, "all", 0, root.count, Double.parseDouble(args[1]));
        top("inclusive", inclusive, 70, root.count);
        top("self", self, 25, root.count);
    }
}
