package fpsprobe.mixin;
import com.mojang.blaze3d.systems.*;
import com.mojang.blaze3d.vulkan.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(VulkanCommandEncoder.class) abstract class Passes {
  @Shadow @Final private VulkanDevice device;
  @Inject(method="createRenderPass",at=@At("HEAD")) private void begin(RenderPassDescriptor d,CallbackInfoReturnable<RenderPassBackend> ci){ fpsprobe.Gpu.begin((VulkanCommandEncoder)(Object)this,d.label().get()); }
  @Inject(method="submitRenderPass",at=@At("TAIL")) private void end(CallbackInfo ci){ fpsprobe.Gpu.end((VulkanCommandEncoder)(Object)this); }
  @Inject(method="submit",at=@At("HEAD")) private void finish(CallbackInfo ci){ fpsprobe.Gpu.mark((VulkanCommandEncoder)(Object)this,"@end"); }
  @Inject(method="submit",at=@At("TAIL")) private void submit(CallbackInfo ci){ fpsprobe.Gpu.submitted((VulkanCommandEncoder)(Object)this,device); }
}
