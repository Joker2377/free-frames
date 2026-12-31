package dev.freeframes.entity;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;

public final class MeshPass implements AutoCloseable {
    private RenderPass pass;
    private OutputTarget target;
    private PreparedRenderType bound;

    static void reserveIndices(int count) {
        RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(count);
    }

    void draw(MeshGroup.Batch batch, MeshFrame frame) {
        var prepared = batch.prepared;
        if (pass == null || target != prepared.outputTarget()) {
            close();
            target = prepared.outputTarget();
            pass = open(target);
            bound = null;
        }
        if (bound != prepared) {
            bind(batch, frame);
            bound = prepared;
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
        for (var texture : batch.prepared.textures()) pass.bindTexture(texture.name(), texture.textureView(), texture.sampler());
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        pass.setIndexBuffer(indices.getBuffer(frame.mostIndices), indices.type());
    }

    private static RenderPass open(OutputTarget output) {
        var target = output.getRenderTarget();
        var color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
        var depth = !target.useDepth ? null
            : RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : target.getDepthTextureView();
        return RenderSystem.getDevice().createCommandEncoder()
            .createRenderPass(() -> "Free Frames meshes", color, Optional.empty(), depth, OptionalDouble.empty());
    }

    @Override
    public void close() {
        if (pass != null) pass.close();
    }
}
