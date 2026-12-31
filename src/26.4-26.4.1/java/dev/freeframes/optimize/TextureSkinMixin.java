package dev.freeframes.optimize;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.textures.GpuSampler;
import dev.freeframes.entity.PlainSkin;
import java.util.function.Supplier;
import net.minecraft.client.renderer.texture.TextureResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextureResources.class)
abstract class TextureSkinMixin implements PlainSkin {
    @Unique private boolean freeframes$plain;

    @Override
    public boolean freeframes$plain() {
        return freeframes$plain;
    }

    @Inject(method = "from2dImage(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/platform/NativeImage;Lcom/mojang/renderpearl/api/textures/GpuSampler;)Lnet/minecraft/client/renderer/texture/TextureResources;",
        at = @At("RETURN"))
    private static void freeframes$examine(Supplier<String> label, NativeImage image, GpuSampler sampler, CallbackInfoReturnable<TextureResources> cir) {
        ((TextureSkinMixin) (Object) cir.getReturnValue()).freeframes$plain = PlainSkin.plain(image);
    }
}
