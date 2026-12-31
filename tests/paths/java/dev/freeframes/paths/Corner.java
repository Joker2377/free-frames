package dev.freeframes.paths;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.joml.Matrix4x3f;
import org.joml.Vector3f;

record Corner(Vector3f place, float u, float v, Integer color, Integer overlay, Integer light, Vector3f normal) {
    private static final int BONE_BYTES = 48;
    private static final int QUAD = 4;
    private static final float NORMAL_STEPS = 127;
    private static final float NORMAL_ROUNDING = FabricLoader.getInstance().isModLoaded("sodium") ? 2 : 1;
    private static final float TOLERANCE = 2.0E-5F;

    static List<Corner> vanilla(ByteBuffer vertices, Layout layout, int first, int count) {
        var corners = new ArrayList<Corner>(count);
        for (int i = first; i < first + count; i++) {
            float u = layout.has("UV0") ? vertices.getFloat(layout.at(i, "UV0")) : Float.NaN;
            float v = layout.has("UV0") ? vertices.getFloat(layout.at(i, "UV0") + 4) : Float.NaN;
            corners.add(new Corner(point(vertices, layout.at(i, "Position")), u, v, word(vertices, layout, i, "Color"), word(vertices, layout, i, "UV1"),
                word(vertices, layout, i, "UV2"), layout.has("Normal") ? normal(vertices, layout.at(i, "Normal")) : null));
        }
        return corners;
    }

    private static Integer word(ByteBuffer from, Layout layout, int index, String name) {
        return layout.has(name) ? from.getInt(layout.at(index, name)) : null;
    }

    private static Vector3f normal(ByteBuffer vertices, int at) {
        return new Vector3f(vertices.get(at), vertices.get(at + 1), vertices.get(at + 2));
    }

    static List<Corner> meshed(ByteBuffer mesh, Layout corner, int count, ByteBuffer instances, Layout instance, int copies, ByteBuffer bones) {
        var corners = new ArrayList<Corner>(count * copies);
        for (int copy = 0; copy < copies; copy++) {
            int bonesAt = instances.getInt(instance.at(copy, "InstanceBones")) / 3;
            for (int i = 0; i < count; i++) {
                var bone = bone(bones, bonesAt + mesh.getInt(corner.at(i, "MeshBone")));
                if (i % QUAD == 0 && bone.determinant() == 0) {
                    i += QUAD - 1;
                    continue;
                }
                float u = Float.NaN;
                float v = Float.NaN;
                if (instance.has("InstanceSprite")) {
                    int sprite = instance.at(copy, "InstanceSprite");
                    float u0 = instances.getFloat(sprite);
                    float v0 = instances.getFloat(sprite + 4);
                    u = u0 + (instances.getFloat(sprite + 8) - u0) * mesh.getFloat(corner.at(i, "MeshUV"));
                    v = v0 + (instances.getFloat(sprite + 12) - v0) * mesh.getFloat(corner.at(i, "MeshUV") + 4);
                }
                Vector3f normal = null;
                if (corner.has("MeshNormal")) {
                    normal = bone.transformDirection(point(mesh, corner.at(i, "MeshNormal"))).normalize().mul(NORMAL_STEPS);
                    normal.set((int) normal.x, (int) normal.y, (int) normal.z);
                }
                corners.add(new Corner(bone.transformPosition(point(mesh, corner.at(i, "MeshPosition"))), u, v, word(instances, instance, copy, "InstanceColor"),
                    word(instances, instance, copy, "InstanceOverlay"), word(instances, instance, copy, "InstanceLight"), normal));
            }
        }
        return corners;
    }

    boolean matches(Corner original) {
        float near = TOLERANCE * Math.max(1, place.length());
        return same(color, original.color) && same(overlay, original.overlay) && same(light, original.light)
            && near(u, original.u) && near(v, original.v)
            && place.equals(original.place, near) && (original.normal == null || normal != null && normal.equals(original.normal, NORMAL_ROUNDING));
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
