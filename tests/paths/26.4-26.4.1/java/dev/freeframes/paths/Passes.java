package dev.freeframes.paths;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.RenderPassLayouts;

final class Passes {
    private Passes() {}

    static RenderPass open(RenderTarget target) {
        return RenderSystem.getDevice().createCommandEncoder()
            .createRenderPass(() -> "Main", RenderPassLayouts.COLOR_DEPTH, target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty());
    }
}
