package dev.freeframes.entity;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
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
        return pipeline.getVertexShader();
    }

    Identifier fragmentShader() {
        return pipeline.getFragmentShader();
    }

    List<ColorTargetState> targets() {
        return Arrays.asList(pipeline.getColorTargetStates());
    }

    boolean compiles() {
        var shaders = Minecraft.getInstance().getShaderManager();
        String source = MeshShader.rewrite(shaders.getShader(Identifier.withDefaultNamespace(vertexShader().getPath()), ShaderType.VERTEX), false);
        String fragment = shaders.getShader(fragmentShader(), ShaderType.FRAGMENT);
        if (source == null || fragment == null || fragment.contains("gl_PrimitiveID")) return false;
        ShaderSource sources = (id, type) -> type == ShaderType.VERTEX && id.equals(vertexShader()) ? source : shaders.getShader(id, type);
        return RenderSystem.getDevice().precompilePipeline(pipeline, sources).isValid();
    }

    void bind(RenderPass pass, PreparedRenderType prepared) {
        pass.setPipeline(pipeline);
        var scissor = prepared.scissorState();
        if (scissor.enabled()) pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
        else pass.disableScissor();
    }
}
