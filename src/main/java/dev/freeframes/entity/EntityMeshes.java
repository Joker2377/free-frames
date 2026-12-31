package dev.freeframes.entity;

import dev.freeframes.Area;
import dev.freeframes.Feature;
import dev.freeframes.Log;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.object.skull.SkullModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix4f;

public final class EntityMeshes {
    private static final int MAX_MODELS = 4096;
    private static final float TOLERANCE = 1.0E-4F;
    private static final Set<Subject> refused = new HashSet<>();
    private static final List<PartMesh> meshes = new ArrayList<>();
    private static int generation;
    private static boolean failed;
    private static boolean shaderPack = ShaderPacks.inUse();
    private static boolean level;
    private static MeshFrame frame;

    private static final ClassValue<Boolean> DRAWS_ITSELF = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return Arrays.stream(type.getMethods()).anyMatch(method -> method.getName().equals("renderToBuffer") && method.getDeclaringClass() != Model.class);
            } catch (LinkageError unknown) {
                return true;
            }
        }
    };

    private EntityMeshes() {}

    private record Subject(Object shape, Object state) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Subject subject && subject.shape == shape && Objects.equals(subject.state, state);
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(shape) * 31 + Objects.hashCode(state);
        }
    }

    private static void refuse(Model<?> model, Object state) {
        refused.add(new Subject(model.root(), state));
        if (state instanceof EntityRenderState) refused.add(new Subject(model.getClass(), state));
    }

    private static boolean isRefused(Model<?> model, Object state) {
        return !refused.isEmpty() && (refused.contains(new Subject(model.root(), state))
            || state instanceof EntityRenderState && refused.contains(new Subject(model.getClass(), state)));
    }

    private enum Shape { EVEN, STRETCHED, SKEWED }

    public static boolean takesModels() {
        return MeshPart.MODELS.ready() && enabled();
    }

    public static boolean takesPlayers() {
        return takesModels() && !Area.PLAYER_MESHES.shared();
    }

    private static boolean enabled() {
        return !failed && !shaderPack && Feature.MESHES.active();
    }

    public static void startLevel() {
        level = true;
    }

    private static boolean takes(MeshPart part) {
        return level && part.ready() && enabled();
    }

    public static void submitted(Model<?> model, Object state, RenderType type, TextureAtlasSprite sprite, boolean linear) {
        if (type.isOutline() || !takesModels()) return;
        boolean unsupported = type.hasBlending() && !MeshPart.TRANSLUCENT.ready() || !linear || MeshPipelines.of(type) == null || AnimatedSprites.cannotKeepRunning(sprite);
        if (unsupported) refuse(model, state);
    }

    public static MeshGroup models(List<ModelFeatureRenderer.Submit<?>> submits, boolean ordered, DrawOrder order,
        Consumer<List<ModelFeatureRenderer.Submit<?>>> original) {
        if (!takes(ordered ? MeshPart.TRANSLUCENT : MeshPart.MODELS)) {
            original.accept(submits);
            return null;
        }
        var group = new MeshGroup(frame(), !ordered);
        List<ModelFeatureRenderer.Submit<?>> rest = new ArrayList<>();
        for (var submit : submits) {
            if (ordered && !rest.isEmpty() && MeshPipelines.of(submit.renderType()) != null) {
                original.accept(rest);
                rest = new ArrayList<>();
                order.freeframes$split();
            }
            if (!take(submit, group, ordered ? order.freeframes$draws() : 0)) rest.add(submit);
        }
        if (!rest.isEmpty()) original.accept(rest);
        return group.isEmpty() ? null : group;
    }

    private static <S> boolean take(ModelFeatureRenderer.Submit<S> submit, MeshGroup group, int before) {
        var pipeline = submit.sheetedDecalPose() == null ? MeshPipelines.of(submit.renderType()) : null;
        if (pipeline == null || isPlayer(submit.model()) && Area.PLAYER_MESHES.shared() || isRefused(submit.model(), submit.state())) return false;
        try {
            var model = submit.model();
            var mesh = mesh(model.root());
            if (mesh == null || DRAWS_ITSELF.get(model.getClass())) {
                refuse(model, submit.state());
                return false;
            }
            var pose = submit.pose().pose();
            int bones = frame.poses.get(model, submit.state(), pose);
            if (bones == PoseCache.MISSING) {
                bones = place(submit, mesh, pose);
                frame.poses.put(model, submit.state(), pose, bones);
            }
            if (bones == PoseCache.REFUSED) {
                refuse(model, submit.state());
                return false;
            }
            var texture = SubmitParts.texture(submit);
            if (texture instanceof TextureAtlasSprite sprite) AnimatedSprites.drawn(sprite);
            group.add(submit.renderType(), pipeline, mesh.mesh, before, bones, submit.tintedColor(), submit.overlayCoords(), submit.lightCoords(),
                texture == null ? 0 : texture.getU(0), texture == null ? 0 : texture.getV(0), texture == null ? 1 : texture.getU(1), texture == null ? 1 : texture.getV(1));
            return true;
        } catch (RuntimeException failure) {
            fail(failure);
            return false;
        }
    }

    private static <S> int place(ModelFeatureRenderer.Submit<S> submit, PartMesh mesh, Matrix4f pose) {
        var shape = shape(pose);
        if (shape == Shape.SKEWED) return PoseCache.REFUSED;
        submit.model().setupAnim(submit.state());
        int start = frame.bones.size();
        if (mesh.place(pose, shape == Shape.STRETCHED, frame.bones)) return start;
        frame.bones.drop(frame.bones.size() - start);
        return PoseCache.REFUSED;
    }

    private static boolean isPlayer(Model<?> model) {
        return model instanceof PlayerModel || model instanceof SkullModel;
    }

    private static PartMesh mesh(ModelPart root) {
        var holder = (PartAccess) (Object) root;
        if (holder.freeframes$known(generation)) return holder.freeframes$mesh();
        var mesh = meshes.size() < MAX_MODELS ? PartMesh.of(root) : null;
        if (mesh != null) meshes.add(mesh);
        holder.freeframes$mesh(generation, mesh);
        return mesh;
    }

    private static Shape shape(Matrix4f pose) {
        float x = pose.m00() * pose.m00() + pose.m01() * pose.m01() + pose.m02() * pose.m02();
        float y = pose.m10() * pose.m10() + pose.m11() * pose.m11() + pose.m12() * pose.m12();
        float z = pose.m20() * pose.m20() + pose.m21() * pose.m21() + pose.m22() * pose.m22();
        float limit = TOLERANCE * Math.max(x, Math.max(y, z));
        float xy = pose.m00() * pose.m10() + pose.m01() * pose.m11() + pose.m02() * pose.m12();
        float yz = pose.m10() * pose.m20() + pose.m11() * pose.m21() + pose.m12() * pose.m22();
        float xz = pose.m00() * pose.m20() + pose.m01() * pose.m21() + pose.m02() * pose.m22();
        if (Math.abs(xy) > limit || Math.abs(yz) > limit || Math.abs(xz) > limit) return Shape.SKEWED;
        return Math.abs(x - y) > limit || Math.abs(y - z) > limit ? Shape.STRETCHED : Shape.EVEN;
    }

    static int placeItem(Matrix4f pose) {
        if (shape(pose) != Shape.EVEN) return PoseCache.REFUSED;
        int bone = frame.bones.reserve(1);
        if (bone < 0) return PoseCache.REFUSED;
        frame.bones.put(bone, pose);
        return bone;
    }

    public static MeshGroup items(List<ItemFeatureRenderer.Submit> submits, boolean ordered, Consumer<List<ItemFeatureRenderer.Submit>> original) {
        if (ordered || !takes(MeshPart.ITEMS)) {
            original.accept(submits);
            return null;
        }
        var group = new MeshGroup(frame(), true);
        var rest = submits;
        try {
            rest = ItemMeshes.take(submits, group);
        } catch (RuntimeException failure) {
            fail(failure);
            group = null;
        }
        if (!rest.isEmpty()) original.accept(rest);
        return group == null || group.isEmpty() ? null : group;
    }

    private static MeshFrame frame() {
        if (frame == null) frame = new MeshFrame();
        return frame;
    }

    public static void upload() {
        level = false;
        if (frame == null) return;
        try {
            frame.upload();
        } catch (RuntimeException failure) {
            frame.instances = null;
            frame.bones.drop(frame.bones.size());
            fail(failure);
        }
        frame = null;
    }

    public static void endFrame() {
        level = false;
        refused.clear();
        MeshPart.update();
        if (!Feature.MESHES.active()) return;
        shaderPack = ShaderPacks.inUse();
        ItemMeshes.endFrame();
        BonePool.endFrame();
    }

    public static void reloaded() {
        generation++;
        meshes.forEach(mesh -> mesh.mesh.close());
        meshes.clear();
        ItemMeshes.clear();
        MeshPipelines.clear();
        refused.clear();
        failed = false;
    }

    static void fail(RuntimeException failure) {
        if (!failed) Log.LOG.warn("Entity meshes disabled until the next resource reload", failure);
        failed = true;
    }
}
