package dev.freeframes.paths;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import java.util.Optional;
import java.util.OptionalDouble;

final class Passes {
    private Passes() {}

    static RenderPass open(RenderTarget target) {
        return RenderSystem.getDevice().createCommandEncoder()
            .createRenderPass(() -> "Main", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty());
    }
}
