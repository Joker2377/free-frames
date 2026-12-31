package dev.freeframes.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

public final class PartMesh {
    private static final int MAX_BONES = 256;
    private static final Quaternionf TURN = new Quaternionf();
    final Mesh mesh;
    final int bones;
    private final Node[] nodes;

    private PartMesh(Mesh mesh, Node[] nodes, int bones) {
        this.mesh = mesh;
        this.nodes = nodes;
        this.bones = bones;
    }

    private static final class Node {
        final ModelPart part;
        final List<ModelPart.Cube> cubes;
        final int cubeCount;
        final Map<String, ModelPart> children;
        final int childCount;
        final Node parent;
        final int bone;
        final Matrix4f place = new Matrix4f();
        boolean hidden;
        boolean stretched;

        Node(ModelPart part, Node parent, int bone) {
            this.part = part;
            this.cubes = ((PartAccess) (Object) part).freeframes$cubes();
            this.cubeCount = cubes.size();
            this.children = ((PartAccess) (Object) part).freeframes$children();
            this.childCount = children.size();
            this.parent = parent;
            this.bone = cubes.isEmpty() ? -1 : bone;
        }

        boolean changed() {
            var now = (PartAccess) (Object) part;
            return now.freeframes$cubes() != cubes || cubes.size() != cubeCount || now.freeframes$children() != children || children.size() != childCount;
        }
    }

    static PartMesh of(ModelPart root) {
        var nodes = new ArrayList<Node>();
        collect(root, null, nodes, 0);
        int bones = (int) nodes.stream().filter(node -> node.bone >= 0).count();
        int quads = 0;
        for (var node : nodes) {
            if (node.part.getClass() != ModelPart.class) return null;
            for (var cube : node.cubes) {
                if (cube.getClass() != ModelPart.Cube.class) return null;
                for (var polygon : cube.polygons) if (polygon.vertices().length != Mesh.QUAD_VERTICES) return null;
                quads += cube.polygons.length;
            }
        }
        if (quads == 0 || bones > MAX_BONES) return null;
        var mesh = new Mesh(quads, out -> {
            for (var node : nodes) {
                for (var cube : node.cubes) {
                    for (var polygon : cube.polygons) {
                        for (var corner : polygon.vertices()) {
                            Mesh.vertex(out, corner.worldX(), corner.worldY(), corner.worldZ(), corner.u(), corner.v(), polygon.normal(), node.bone);
                        }
                    }
                }
            }
        });
        return new PartMesh(mesh, nodes.toArray(Node[]::new), bones);
    }

    private static int collect(ModelPart part, Node parent, List<Node> nodes, int bone) {
        var node = new Node(part, parent, bone);
        nodes.add(node);
        if (node.bone >= 0) bone++;
        for (var child : node.children.values()) bone = collect(child, node, nodes, bone);
        return bone;
    }

    boolean place(Matrix4f pose, boolean stretched, BoneBuffer out) {
        int start = out.reserve(bones);
        if (start < 0) return false;
        for (var node : nodes) {
            var part = node.part;
            if (part.skipDraw || node.changed()) return false;
            var parent = node.parent;
            node.hidden = !part.visible || parent != null && parent.hidden;
            if (node.hidden) {
                if (node.bone >= 0) out.hide(start + node.bone);
                continue;
            }
            boolean turned = part.xRot != 0 || part.yRot != 0 || part.zRot != 0;
            boolean above = parent == null ? stretched : parent.stretched;
            if (above && turned) return false;
            var place = node.place.set(parent == null ? pose : parent.place).translate(part.x / 16, part.y / 16, part.z / 16);
            if (turned) place.rotate(TURN.rotationZYX(part.zRot, part.yRot, part.xRot));
            if (part.xScale != 1 || part.yScale != 1 || part.zScale != 1) place.scale(part.xScale, part.yScale, part.zScale);
            node.stretched = above || part.xScale != part.yScale || part.yScale != part.zScale;
            if (node.bone < 0) continue;
            out.put(start + node.bone, place);
        }
        return true;
    }
}
