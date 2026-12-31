package dev.freeframes.entity;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.freeframes.Log;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

final class MeshPipelines {
    static final VertexFormat VERTEX = VertexFormat.builder(0)
        .addAttribute("MeshPosition", GpuFormat.RGB32_FLOAT)
        .addAttribute("MeshUV", GpuFormat.RG32_FLOAT)
        .addAttribute("MeshNormal", GpuFormat.RGB32_FLOAT)
        .addAttribute("MeshBone", GpuFormat.R32_SINT)
        .build();
    static final VertexFormat INSTANCE = VertexFormat.builder(1)
        .addAttribute("InstanceColor", GpuFormat.RGBA8_UNORM)
        .addAttribute("InstanceOverlay", GpuFormat.RG16_SINT)
        .addAttribute("InstanceLight", GpuFormat.RG16_SINT)
        .addAttribute("InstanceBones", GpuFormat.R32_SINT)
        .addAttribute("InstanceSprite", GpuFormat.RGBA32_FLOAT)
        .build();
    private static final BindGroupLayout BONES = BindGroupLayout.builder()
        .withUniform(MeshShader.BONES, UniformType.TEXEL_BUFFER, GpuFormat.RGBA32_FLOAT).build();
    private static final Set<Identifier> SHADERS = Set.of(shader("entity"), shader("item"), shader("glint"));
    private static final Reference2ObjectOpenHashMap<RenderPipeline, RenderPipeline> copies = new Reference2ObjectOpenHashMap<>();

    private MeshPipelines() {}

    private static Identifier shader(String name) {
        return Identifier.withDefaultNamespace("core/" + name);
    }

    static RenderPipeline of(RenderType type) {
        if (type.sortOnUpload() || type.isOutline()) return null;
        var pipeline = type.pipeline();
        if (copies.containsKey(pipeline)) return copies.get(pipeline);
        var copy = supports(pipeline) ? tryCompile(pipeline) : null;
        copies.put(pipeline, copy);
        return copy;
    }

    static void clear() {
        copies.clear();
    }

    private static boolean supports(RenderPipeline pipeline) {
        return SHADERS.contains(pipeline.getVertexShader()) && pipeline.getPrimitiveTopology() == PrimitiveTopology.QUADS;
    }

    private static RenderPipeline tryCompile(RenderPipeline original) {
        try {
            return compile(original);
        } catch (RuntimeException failure) {
            Log.LOG.warn("Cannot draw {} from meshes", original.getLocation(), failure);
            return null;
        }
    }

    private static RenderPipeline compile(RenderPipeline original) {
        var shaders = Minecraft.getInstance().getShaderManager();
        var vertexShader = Identifier.fromNamespaceAndPath("freeframes", original.getVertexShader().getPath());
        String source = MeshShader.rewrite(shaders.getShader(original.getVertexShader(), ShaderType.VERTEX));
        String fragment = shaders.getShader(original.getFragmentShader(), ShaderType.FRAGMENT);
        if (source == null || fragment == null || fragment.contains("gl_PrimitiveID")) return null;
        var copy = copy(original, vertexShader);
        ShaderSource sources = (id, type) -> type == ShaderType.VERTEX && id.equals(vertexShader) ? source : shaders.getShader(id, type);
        if (RenderSystem.getDevice().precompilePipeline(copy, sources).isValid()) return copy;
        Log.LOG.warn("Cannot draw {} from meshes with the current shaders", original.getLocation());
        return null;
    }

    private static RenderPipeline copy(RenderPipeline original, Identifier vertexShader) {
        var builder = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("freeframes", original.getLocation().getPath()))
            .withVertexShader(vertexShader)
            .withFragmentShader(original.getFragmentShader())
            .withVertexBinding(0, VERTEX)
            .withVertexBinding(1, INSTANCE)
            .withPrimitiveTopology(original.getPrimitiveTopology())
            .withPolygonMode(original.getPolygonMode())
            .withCull(original.isCull())
            .withDepthStencilState(Optional.ofNullable(original.getDepthStencilState()))
            .withBindGroupLayout(BONES);
        original.getBindGroupLayouts().forEach(builder::withBindGroupLayout);
        var targets = original.getColorTargetStates();
        for (int slot = 0; slot < targets.length; slot++) if (targets[slot] != null) builder.withColorTargetState(slot, targets[slot]);
        var defines = original.getShaderDefines();
        defines.flags().forEach(builder::withShaderDefine);
        defines.values().forEach((name, value) -> {
            if (value.matches("-?\\d+")) builder.withShaderDefine(name, Integer.parseInt(value));
            else builder.withShaderDefine(name, Float.parseFloat(value));
        });
        return builder.build();
    }
}
