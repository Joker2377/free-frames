package dev.loadweave.optimize;

import com.mojang.blaze3d.platform.NativeImage;
import dev.loadweave.entity.PlainSkin;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ReloadableTexture.class)
abstract class PackSkinMixin implements PlainSkin {
    @Unique private boolean loadweave$plain;

    @Override
    public boolean loadweave$plain() {
        return loadweave$plain;
    }

    @Inject(method = "doLoad", at = @At("HEAD"))
    private void loadweave$examine(NativeImage image, CallbackInfo ci) {
        loadweave$plain = PlainSkin.plain(image);
    }
}
