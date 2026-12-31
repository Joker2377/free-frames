package dev.freeframes.entity;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import java.util.List;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

record MeshPipeline(RenderPipeline pipeline, boolean glint) {
    private static final BindGroupLayout BONES = BindGroupLayout.builder()
        .withUniform(MeshShader.BONES, UniformType.TEXEL_BUFFER, GpuFormat.RGBA32_FLOAT).build();

    MeshPipeline(RenderPipeline original) {
        this(original, original == RenderPipelines.GLINT);
    }

    static RenderPipeline original(RenderType type) {
        return type.pipeline();
    }

    static RenderPipeline.Builder builder() {
        return RenderPipeline.builder().withVertexBinding(0, format(0)).withVertexBinding(1, format(1)).withBindGroupLayout(BONES);
    }

    private static VertexFormat format(int buffer) {
        var format = VertexFormat.builder(buffer);
        for (var input : MeshInput.of(buffer)) format.addAttribute(input.attribute, GpuFormat.valueOf(input.format));
        return format.build();
    }

    boolean hasQuads() {
        return pipeline.getPrimitiveTopology() == PrimitiveTopology.QUADS;
    }

    Identifier vertexShader() {
        return pipeline.getShaders().get(ShaderType.VERTEX);
    }

    Identifier fragmentShader() {
        return pipeline.getShaders().get(ShaderType.FRAGMENT);
    }

    List<ColorTargetState> targets() {
        return pipeline.getColorTargetStates();
    }

    boolean compiles() {
        return MeshSources.usable(vertexShader(), fragmentShader()) && RenderSystem.getCompiledPipelineNullable(pipeline) != null;
    }

    void bind(RenderPass pass, PreparedRenderType prepared) {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
        var scissor = prepared.scissorState();
        if (scissor.enabled()) pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
    }
}
