package dev.freeframes.optimize;

import dev.freeframes.SidebarText;
import net.minecraft.client.gui.font.FontSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FontSet.class)
abstract class FontInvalidationMixin {
    @Inject(method = "resetTextures", at = @At("HEAD"), require = 1)
    private void freeframes$invalidate(CallbackInfo ci) {
        SidebarText.invalidateFonts();
    }
}
