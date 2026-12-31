package dev.freeframes.optimize;

import dev.freeframes.entity.DrawOrder;
import java.util.List;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer$Group")
abstract class DrawOrderMixin implements DrawOrder {
    @Shadow @Final private List<StagedVertexBuffer.Draw> draws;
    @Shadow private RenderType lastRenderType;

    @Override
    public int freeframes$draws() {
        return draws.size();
    }

    @Override
    public void freeframes$split() {
        lastRenderType = null;
    }
}
