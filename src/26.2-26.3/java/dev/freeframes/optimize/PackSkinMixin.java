package dev.freeframes.optimize;

import com.mojang.blaze3d.platform.NativeImage;
import dev.freeframes.entity.PlainSkin;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ReloadableTexture.class)
abstract class PackSkinMixin implements PlainSkin {
    @Unique private boolean freeframes$plain;

    @Override
    public boolean freeframes$plain() {
        return freeframes$plain;
    }

    @Inject(method = "doLoad", at = @At("HEAD"))
    private void freeframes$examine(NativeImage image, CallbackInfo ci) {
        freeframes$plain = PlainSkin.plain(image);
    }
}
