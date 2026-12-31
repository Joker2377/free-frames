package behaviour;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.fabricmc.loader.api.FabricLoader;

final class Switches {
    static final boolean PRESENT = FabricLoader.getInstance().isModLoaded("freeframes");
    private static final String MESHES = "dev.freeframes.entity.EntityMeshes";
    private static boolean on = true;

    private Switches() {}

    private static Field field(String owner, String name) throws ReflectiveOperationException {
        return field(Class.forName(owner), name);
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Object call(Object target, Class<?> owner, String name) throws ReflectiveOperationException {
        var method = owner.getDeclaredMethod(name);
        method.setAccessible(true);
        return method.invoke(target);
    }

    static void set(boolean value) {
        if (!PRESENT) return;
        try {
            var failed = field(MESHES, "failed");
            if (on && failed.getBoolean(null)) System.out.println("PROBE meshes failed");
            on = value;
            failed.setBoolean(null, !value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void force() {
        try {
            for (var area : Class.forName("dev.freeframes.Area").getEnumConstants()) field(area.getClass(), "others").set(area, Set.of());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void frame() {
        if (!PRESENT || on) return;
        try {
            Class.forName("dev.freeframes.SidebarText").getMethod("invalidateFonts").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void report(String when) {
        if (!PRESENT) return;
        try {
            for (var feature : Class.forName("dev.freeframes.Feature").getEnumConstants()) {
                System.out.println("PROBE feature " + feature + " " + call(feature, feature.getClass(), "active"));
            }
            for (var area : Class.forName("dev.freeframes.Area").getEnumConstants()) {
                System.out.println("PROBE yields " + area + " " + call(area, area.getClass(), "others"));
            }
            var parts = Class.forName("dev.freeframes.entity.MeshPart");
            for (var part : parts.getEnumConstants()) System.out.println("PROBE part " + part + " " + call(part, parts, "ready"));
            System.out.println("PROBE meshes " + when + " enabled=" + call(null, Class.forName(MESHES), "enabled")
                + " models=" + ((Collection<?>) field(MESHES, "meshes").get(null)).size()
                + " items=" + field("dev.freeframes.entity.ItemMeshes", "count").get(null));
            shapes();
            Effects.models();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void shapes() throws ReflectiveOperationException {
        var totals = new TreeMap<String, Integer>();
        var roots = new TreeMap<String, Set<Object>>();
        for (var mesh : (Collection<?>) field(MESHES, "meshes").get(null)) {
            var root = ((Object[]) read(mesh, "nodes"))[0];
            var part = read(root, "part");
            var name = new TreeSet<>(((Map<?, ?>) read(part, "children")).keySet()).toString();
            totals.merge(name, 1, Integer::sum);
            roots.computeIfAbsent(name, key -> Collections.newSetFromMap(new IdentityHashMap<>())).add(part);
        }
        totals.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(5)
            .forEach(e -> System.out.println("PROBE shape " + e.getValue() + " roots=" + roots.get(e.getKey()).size() + " " + e.getKey()));
    }

    private static Object read(Object owner, String name) {
        return read(owner, owner.getClass(), name);
    }

    @SuppressWarnings("unchecked")
    static <T> T read(Object owner, Class<?> type, String name) {
        try {
            return (T) field(type, name).get(owner);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
