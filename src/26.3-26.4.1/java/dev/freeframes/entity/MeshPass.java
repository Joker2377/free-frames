package dev.freeframes.entity;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;

public final class MeshPass implements AutoCloseable {
    private final RenderPass pass;
    private PreparedRenderType bound;

    public MeshPass(RenderPass pass) {
        this.pass = pass;
    }

    static void reserveIndices(int count) {
        RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(count);
    }

    void draw(MeshGroup.Batch batch, MeshFrame frame) {
        if (bound != batch.prepared) {
            bind(batch, frame);
            bound = batch.prepared;
        }
        pass.setVertexBuffer(0, batch.mesh.vertices.gpu().slice());
        pass.setVertexBuffer(1, frame.instances.gpu().slice(frame.instancesStart + batch.start, (long) batch.data.size() * Integer.BYTES));
        pass.drawIndexed(batch.mesh.indices, batch.copies(), 0, 0, 0);
    }

    private void bind(MeshGroup.Batch batch, MeshFrame frame) {
        batch.pipeline.bind(pass, batch.prepared);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", batch.prepared.dynamicTransforms());
        pass.setUniform(MeshShader.BONES, frame.boneBuffer.gpu());
        for (var texture : batch.prepared.textures()) pass.setUniform(texture.name(), texture.textureView(), texture.sampler());
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        pass.setIndexBuffer(indices.getBuffer(), indices.type());
    }

    @Override
    public void close() {}
}
