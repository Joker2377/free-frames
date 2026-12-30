package fpsprobe.mixin;
import fpsprobe.Probe; import java.util.List;
import net.minecraft.client.renderer.feature.*;
import org.spongepowered.asm.mixin.*; import org.spongepowered.asm.mixin.injection.*; import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=ItemFeatureRenderer.class,priority=500)
abstract class Items {
    @Inject(method="buildGroup",at=@At("HEAD")) private void items(FeatureFrameContext c,List<ItemFeatureRenderer.Submit> l,CallbackInfo ci){ Probe.items(l); }
}
