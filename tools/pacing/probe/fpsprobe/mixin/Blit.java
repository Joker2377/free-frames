package fpsprobe.mixin;
import com.mojang.blaze3d.systems.CommandEncoderBackend;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vulkan.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(VulkanGpuSurface.class) abstract class Blit {
  @Inject(method="blitFromTexture",at=@At("HEAD")) private void blit(CommandEncoderBackend e,GpuTextureView v,CallbackInfo ci){ fpsprobe.Gpu.mark((VulkanCommandEncoder)e,"@blit"); }
}
