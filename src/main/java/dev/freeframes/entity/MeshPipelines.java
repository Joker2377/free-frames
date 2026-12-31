package dev.freeframes.entity;

import dev.freeframes.Log;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

final class MeshPipelines {
    private static final Set<Identifier> SHADERS = Set.of(shader("entity"), shader("item"), shader("glint"));
    private static final Reference2ObjectOpenHashMap<Object, MeshPipeline> copies = new Reference2ObjectOpenHashMap<>();

    private MeshPipelines() {}

    private static Identifier shader(String name) {
        return Identifier.withDefaultNamespace("core/" + name);
    }

    static MeshPipeline of(RenderType type) {
        if (type.sortOnUpload() || type.isOutline() || SubmitParts.drawnInStages(type)) return null;
        var original = MeshPipeline.original(type);
        if (copies.containsKey(original)) return copies.get(original);
        var found = new MeshPipeline(original);
        var copy = supports(found) ? tryCompile(found) : null;
        copies.put(original, copy);
        return copy;
    }

    static void clear() {
        copies.clear();
    }

    private static boolean supports(MeshPipeline original) {
        var format = original.pipeline().getVertexFormatBinding(0);
        return SHADERS.contains(original.vertexShader()) && original.hasQuads() && format != null
            && format.getElements().stream().allMatch(element -> MeshShader.fills(element.name()));
    }

    private static MeshPipeline tryCompile(MeshPipeline original) {
        try {
            var copy = copy(original);
            if (copy.compiles()) return copy;
            Log.LOG.warn("Cannot draw {} from meshes with the current shaders", original.pipeline().getLocation());
        } catch (RuntimeException failure) {
            Log.LOG.warn("Cannot draw {} from meshes", original.pipeline().getLocation(), failure);
        }
        return null;
    }

    private static MeshPipeline copy(MeshPipeline original) {
        var from = original.pipeline();
        var builder = MeshPipeline.builder()
            .withLocation(own(from.getLocation()))
            .withVertexShader(own(original.vertexShader()))
            .withFragmentShader(original.fragmentShader())
            .withPrimitiveTopology(from.getPrimitiveTopology())
            .withPolygonMode(from.getPolygonMode())
            .withCull(from.isCull())
            .withDepthStencilState(Optional.ofNullable(from.getDepthStencilState()));
        from.getBindGroupLayouts().forEach(builder::withBindGroupLayout);
        var targets = original.targets();
        for (int slot = 0; slot < targets.size(); slot++) if (targets.get(slot) != null) builder.withColorTargetState(slot, targets.get(slot));
        var defines = from.getShaderDefines();
        defines.flags().forEach(builder::withShaderDefine);
        defines.values().forEach((name, value) -> {
            if (value.matches("-?\\d+")) builder.withShaderDefine(name, Integer.parseInt(value));
            else builder.withShaderDefine(name, Float.parseFloat(value));
        });
        return new MeshPipeline(builder.build(), original.glint());
    }

    private static Identifier own(Identifier original) {
        return Identifier.fromNamespaceAndPath("freeframes", original.getPath());
    }
}
