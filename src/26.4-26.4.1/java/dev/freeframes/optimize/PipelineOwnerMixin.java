package dev.freeframes.optimize;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.freeframes.entity.PipelineOwner;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(RenderType.class)
abstract class PipelineOwnerMixin implements PipelineOwner {
    @Shadow @Final private RenderPipeline nonOitPipeline;

    @Override
    public RenderPipeline freeframes$pipeline() {
        return nonOitPipeline;
    }
}
