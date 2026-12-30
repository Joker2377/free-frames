package fpsprobe.mixin;

import fpsprobe.Probe;
import java.util.List;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderTypeFeatureRenderer.class, priority = 500)
abstract class Items {
    @SuppressWarnings("unchecked")
    @Inject(method = "prepareGroup", at = @At("HEAD"))
    private void items(FeatureFrameContext context, List<?> submits, boolean ordered, CallbackInfo ci) {
        if ((Object) this instanceof ItemFeatureRenderer) Probe.items((List<ItemFeatureRenderer.Submit>) submits);
    }
}
