package dev.freeframes.paths;

import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.joml.Matrix4x3f;
import org.joml.Vector3f;

record Corner(Vector3f place, float u, float v, Integer color, Integer overlay, Integer light, Vector3f normal) {
    private static final int MESH_BYTES = 36;
    private static final int INSTANCE_BYTES = 32;
    private static final int BONE_BYTES = 48;
    private static final int QUAD = 4;
    private static final float NORMAL_STEPS = 127;
    private static final float NORMAL_ROUNDING = FabricLoader.getInstance().isModLoaded("sodium") ? 2 : 1;
    private static final float TOLERANCE = 2.0E-5F;

    static List<Corner> vanilla(ByteBuffer vertices, VertexFormat format, int first, int count) {
        var corners = new ArrayList<Corner>(count);
        for (int i = first; i < first + count; i++) {
            int start = i * format.getVertexSize();
            int uv = start + format.getElement("UV0").offset();
            corners.add(new Corner(point(vertices, start + format.getElement("Position").offset()), vertices.getFloat(uv), vertices.getFloat(uv + 4),
                word(vertices, format, start, "Color"), word(vertices, format, start, "UV1"), word(vertices, format, start, "UV2"), normal(vertices, format, start)));
        }
        return corners;
    }

    private static Integer word(ByteBuffer vertices, VertexFormat format, int start, String name) {
        return format.contains(name) ? vertices.getInt(start + format.getElement(name).offset()) : null;
    }

    private static Vector3f normal(ByteBuffer vertices, VertexFormat format, int start) {
        if (!format.contains("Normal")) return null;
        int at = start + format.getElement("Normal").offset();
        return new Vector3f(vertices.get(at), vertices.get(at + 1), vertices.get(at + 2));
    }

    static List<Corner> meshed(ByteBuffer mesh, int count, ByteBuffer instances, int copies, ByteBuffer bones) {
        var corners = new ArrayList<Corner>(count * copies);
        for (int copy = 0; copy < copies; copy++) {
            int own = copy * INSTANCE_BYTES;
            for (int i = 0; i < count; i++) {
                int at = i * MESH_BYTES;
                var bone = bone(bones, instances.getInt(own + 12) / 3 + mesh.getInt(at + 32));
                if (i % QUAD == 0 && bone.determinant() == 0) {
                    i += QUAD - 1;
                    continue;
                }
                float u0 = instances.getFloat(own + 16);
                float v0 = instances.getFloat(own + 20);
                float u = u0 + (instances.getFloat(own + 24) - u0) * mesh.getFloat(at + 12);
                float v = v0 + (instances.getFloat(own + 28) - v0) * mesh.getFloat(at + 16);
                var normal = bone.transformDirection(point(mesh, at + 20)).normalize().mul(NORMAL_STEPS);
                normal.set((int) normal.x, (int) normal.y, (int) normal.z);
                corners.add(new Corner(bone.transformPosition(point(mesh, at)), u, v, instances.getInt(own), instances.getInt(own + 4), instances.getInt(own + 8), normal));
            }
        }
        return corners;
    }

    boolean matches(Corner original) {
        float near = TOLERANCE * Math.max(1, place.length());
        return same(color, original.color) && same(overlay, original.overlay) && same(light, original.light)
            && near(u, original.u) && near(v, original.v)
            && place.equals(original.place, near) && (original.normal == null || normal.equals(original.normal, NORMAL_ROUNDING));
    }

    private static boolean near(float own, float original) {
        return !Float.isFinite(own) && !Float.isFinite(original) || Math.abs(own - original) <= TOLERANCE;
    }

    private static boolean same(Integer own, Integer original) {
        return original == null || original.equals(own);
    }

    private static Vector3f point(ByteBuffer from, int at) {
        return new Vector3f(from.getFloat(at), from.getFloat(at + 4), from.getFloat(at + 8));
    }

    private static Matrix4x3f bone(ByteBuffer bones, int index) {
        int at = index * BONE_BYTES;
        var rows = new float[12];
        for (int i = 0; i < rows.length; i++) rows[i] = bones.getFloat(at + i * Float.BYTES);
        return new Matrix4x3f(rows[0], rows[4], rows[8], rows[1], rows[5], rows[9], rows[2], rows[6], rows[10], rows[3], rows[7], rows[11]);
    }
}
