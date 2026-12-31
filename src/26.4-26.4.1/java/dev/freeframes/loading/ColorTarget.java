package dev.freeframes.loading;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.util.Optional;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import org.joml.Vector4f;

final class ColorTarget {
    private static final RenderPipeline OPAQUE_COPY = RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath("freeframes", "pipeline/opaque_copy"))
        .withVertexShader("core/screentriangle")
        .withFragmentShader("core/blit_screen")
        .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
        .withColorTargetState(new ColorTargetState(Optional.empty(), ColorTargetState.WRITE_COLOR))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .build();

    private ColorTarget() {}

    static RenderTarget copy(RenderTarget source) {
        var copy = new TextureTarget("Free Frames frame", source.width, source.height, source.getColorTexture().getFormat(), null);
        try {
            var encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.clearColorTexture(copy.getColorTexture(), new Vector4f(0, 0, 0, 1));
            try (var pass = encoder.createRenderPass(() -> "Free Frames frame", RenderPassLayouts.COLOR_ONLY, copy.getColorTextureView())) {
                pass.setPipeline(RenderSystem.getCompiledPipeline(OPAQUE_COPY, pass.activeSubpass()));
                pass.setUniform("InSampler", source.getColorTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
                pass.draw(3, 1, 0, 0);
            }
            return copy;
        } catch (RuntimeException failure) {
            copy.destroyBuffers();
            throw failure;
        }
    }

    static TextureSetup texture(RenderTarget image) {
        return TextureSetup.singleTexture(image.getColorTextureView(),
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
    }
}
