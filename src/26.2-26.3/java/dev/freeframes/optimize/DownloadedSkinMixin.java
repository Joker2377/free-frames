package dev.freeframes.optimize;

import com.mojang.blaze3d.platform.NativeImage;
import dev.freeframes.entity.PlainSkin;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DynamicTexture.class)
abstract class DownloadedSkinMixin implements PlainSkin {
    @Shadow private NativeImage pixels;
    @Unique private boolean freeframes$examined;
    @Unique private boolean freeframes$plain;

    @Override
    public boolean freeframes$plain() {
        if (!freeframes$examined) {
            freeframes$examined = true;
            freeframes$plain = PlainSkin.plain(pixels);
        }
        return freeframes$plain;
    }

    @Inject(method = "upload", at = @At("HEAD"))
    private void freeframes$examineAgain(CallbackInfo ci) {
        freeframes$examined = false;
    }
}
