package dev.freeframes.paths;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

abstract class Recording {
    static final String BONES = "Bones";
    private static final String MESH_BUFFER = "Free Frames mesh";
    private static final String OWN = "freeframes:";

    record Draw(String pass, String pipeline, Map<String, Object> inputs, List<Corner> corners) {
        boolean meshed() {
            return own(pipeline);
        }

        String shader() {
            return pipeline.substring(pipeline.indexOf(':') + 1);
        }

        @Override
        public String toString() {
            return pass + " " + pipeline;
        }
    }

    final List<Draw> draws = new ArrayList<>();
    final List<BooleanSupplier> meshes = new ArrayList<>();
    final List<String> compiled = new ArrayList<>();
    final List<String> broken = new ArrayList<>();

    static boolean own(String pipeline) {
        return pipeline.startsWith(OWN);
    }

    void made(String label, BooleanSupplier closed) {
        if (label.equals(MESH_BUFFER)) meshes.add(closed);
    }

    void draw(String pass, String pipeline, Map<String, Object> inputs, Layout[] layouts, ByteBuffer[] vertices, ByteBuffer bones, int indices, int copies, int first, int base) {
        int corners = indices / 6 * 4;
        var drawn = own(pipeline) ? Corner.meshed(vertices[0], layouts[0], corners, vertices[1], layouts[1], copies, bones)
            : Corner.vanilla(vertices[0], layouts[0], base + first / 6 * 4, corners);
        draws.add(new Draw(pass, pipeline, Map.copyOf(inputs), drawn));
    }

    static ByteBuffer copy(ByteBuffer bytes) {
        return ByteBuffer.allocate(bytes.remaining()).put(bytes).flip();
    }

    @SuppressWarnings("unchecked")
    static <T> T proxy(Class<T> type, InvocationHandler special) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (self, method, args) -> {
            Object answer = special.invoke(self, method, args);
            if (answer != null) return answer;
            if (method.isDefault()) return InvocationHandler.invokeDefault(self, method, args);
            var returns = method.getReturnType();
            if (returns == boolean.class) return false;
            if (returns == int.class) return 0;
            if (returns == long.class) return 0L;
            if (returns == List.class) return List.of();
            if (returns == void.class) return null;
            throw new UnsupportedOperationException(method.toString());
        });
    }
}
