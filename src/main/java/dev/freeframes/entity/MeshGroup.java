package dev.freeframes.entity;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;

public final class MeshGroup {
    static final int INSTANCE_INTS = MeshInput.INSTANCE_BYTES / Integer.BYTES;
    private final MeshFrame frame;
    private final boolean reorder;
    private final List<Batch> batches = new ArrayList<>();
    private int drawn;

    MeshGroup(MeshFrame frame, boolean reorder) {
        this.frame = frame;
        this.reorder = reorder;
    }

    static final class Batch {
        final RenderType type;
        final PreparedRenderType prepared;
        final MeshPipeline pipeline;
        final Mesh mesh;
        final int before;
        final IntArrayList data = new IntArrayList(INSTANCE_INTS * 4);
        int start;

        private Batch(RenderType type, PreparedRenderType prepared, MeshPipeline pipeline, Mesh mesh, int before) {
            this.type = type;
            this.prepared = prepared;
            this.pipeline = pipeline;
            this.mesh = mesh;
            this.before = before;
        }

        int copies() {
            return data.size() / INSTANCE_INTS;
        }
    }

    void add(RenderType type, MeshPipeline pipeline, Mesh mesh, int before, int bones, int color, int overlay, int light, float u0, float v0, float u1, float v1) {
        var data = batch(type, pipeline, mesh, before).data;
        data.add(color & 0xFF00FF00 | color >>> 16 & 0xFF | (color & 0xFF) << 16);
        data.add(overlay);
        data.add(light);
        data.add(bones * BoneBuffer.TEXELS);
        data.add(Float.floatToRawIntBits(u0));
        data.add(Float.floatToRawIntBits(v0));
        data.add(Float.floatToRawIntBits(u1));
        data.add(Float.floatToRawIntBits(v1));
    }

    private Batch batch(RenderType type, MeshPipeline pipeline, Mesh mesh, int before) {
        PreparedRenderType prepared = null;
        int at = batches.size();
        for (int i = batches.size() - 1; i >= 0; i--) {
            var batch = batches.get(i);
            if (batch.before != before) break;
            if (batch.type == type) {
                if (batch.mesh == mesh) return batch;
                if (prepared == null && reorder) at = i + 1;
                prepared = batch.prepared;
            }
            if (!reorder && !(pipeline.glint() && batch.pipeline.glint())) break;
        }
        var batch = new Batch(type, prepared == null ? type.prepare() : prepared, pipeline, mesh, before);
        batches.add(at, batch);
        frame.add(batch);
        return batch;
    }

    boolean isEmpty() {
        return batches.isEmpty();
    }

    public void draw(int upTo, MeshPass pass) {
        if (drawn == batches.size() || batches.get(drawn).before > upTo || frame.instances == null) return;
        try (pass) {
            while (drawn < batches.size() && batches.get(drawn).before <= upTo) pass.draw(batches.get(drawn++), frame);
        } catch (RuntimeException failure) {
            EntityMeshes.fail(failure);
        }
    }
}
