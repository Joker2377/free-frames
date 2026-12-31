package dev.freeframes.entity;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

public final class MeshGroup {
    static final int INSTANCE_INTS = MeshPipelines.INSTANCE.getVertexSize() / Integer.BYTES;
    private static final int ONE = Float.floatToRawIntBits(1);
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
        final RenderPipeline pipeline;
        final Mesh mesh;
        final int before;
        final IntArrayList data = new IntArrayList(INSTANCE_INTS * 4);
        long start;

        private Batch(RenderType type, PreparedRenderType prepared, RenderPipeline pipeline, Mesh mesh, int before) {
            this.type = type;
            this.prepared = prepared;
            this.pipeline = pipeline;
            this.mesh = mesh;
            this.before = before;
        }
    }

    void add(RenderType type, RenderPipeline pipeline, Mesh mesh, int before, int bones, int color, int overlay, int light, TextureAtlasSprite sprite) {
        var data = batch(type, pipeline, mesh, before).data;
        data.add(color & 0xFF00FF00 | color >>> 16 & 0xFF | (color & 0xFF) << 16);
        data.add(overlay);
        data.add(light);
        data.add(bones * BoneBuffer.TEXELS);
        data.add(sprite == null ? 0 : Float.floatToRawIntBits(sprite.getU0()));
        data.add(sprite == null ? 0 : Float.floatToRawIntBits(sprite.getV0()));
        data.add(sprite == null ? ONE : Float.floatToRawIntBits(sprite.getU1()));
        data.add(sprite == null ? ONE : Float.floatToRawIntBits(sprite.getV1()));
    }

    private Batch batch(RenderType type, RenderPipeline pipeline, Mesh mesh, int before) {
        PreparedRenderType prepared = null;
        boolean anyOrder = reorder || type.pipeline() == RenderPipelines.GLINT;
        for (int i = batches.size() - 1; i >= 0; i--) {
            var batch = batches.get(i);
            if (batch.before != before) break;
            if (batch.type == type) {
                if (batch.mesh == mesh) return batch;
                prepared = batch.prepared;
            }
            if (!anyOrder || !reorder && batch.type.pipeline() != RenderPipelines.GLINT) break;
        }
        var batch = new Batch(type, prepared == null ? type.prepare() : prepared, pipeline, mesh, before);
        batches.add(batch);
        frame.add(batch);
        return batch;
    }

    boolean isEmpty() {
        return batches.isEmpty();
    }

    public void draw(int upTo) {
        if (drawn == batches.size() || batches.get(drawn).before > upTo || frame.instances == null) return;
        var storage = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        var indices = storage.getBuffer(frame.mostIndices);
        RenderPass pass = null;
        OutputTarget target = null;
        PreparedRenderType bound = null;
        try {
            while (drawn < batches.size() && batches.get(drawn).before <= upTo) {
                var batch = batches.get(drawn++);
                if (pass == null || target != batch.prepared.outputTarget()) {
                    if (pass != null) pass.close();
                    target = batch.prepared.outputTarget();
                    pass = open(target);
                    bound = null;
                }
                if (bound != batch.prepared) {
                    bind(pass, batch);
                    bound = batch.prepared;
                    pass.setIndexBuffer(indices, storage.type());
                }
                pass.setVertexBuffer(0, batch.mesh.vertices.slice());
                pass.setVertexBuffer(1, frame.instances.slice(batch.start, (long) batch.data.size() * Integer.BYTES));
                pass.drawIndexed(batch.mesh.indices, batch.data.size() / INSTANCE_INTS, 0, 0, 0);
            }
        } catch (RuntimeException failure) {
            EntityMeshes.fail(failure);
        } finally {
            if (pass != null) pass.close();
        }
    }

    private void bind(RenderPass pass, Batch batch) {
        var prepared = batch.prepared;
        pass.setPipeline(batch.pipeline);
        var scissor = prepared.scissorState();
        if (scissor.enabled()) pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
        else pass.disableScissor();
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", prepared.dynamicTransforms());
        pass.setUniform(MeshShader.BONES, frame.boneBuffer);
        for (var texture : prepared.textures()) pass.bindTexture(texture.name(), texture.textureView(), texture.sampler());
    }

    private static RenderPass open(OutputTarget output) {
        var target = output.getRenderTarget();
        var color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
        var depth = !target.useDepth ? null
            : RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : target.getDepthTextureView();
        return RenderSystem.getDevice().createCommandEncoder()
            .createRenderPass(() -> "Free Frames meshes", color, Optional.empty(), depth, OptionalDouble.empty());
    }
}
