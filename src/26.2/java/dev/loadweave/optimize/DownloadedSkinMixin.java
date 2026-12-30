package dev.loadweave.optimize;

import com.mojang.blaze3d.platform.NativeImage;
import dev.loadweave.entity.PlainSkin;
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
    @Unique private boolean loadweave$examined;
    @Unique private boolean loadweave$plain;

    @Override
    public boolean loadweave$plain() {
        if (!loadweave$examined) {
            loadweave$examined = true;
            loadweave$plain = PlainSkin.plain(pixels);
        }
        return loadweave$plain;
    }

    @Inject(method = "upload", at = @At("HEAD"))
    private void loadweave$examineAgain(CallbackInfo ci) {
        loadweave$examined = false;
    }
}
