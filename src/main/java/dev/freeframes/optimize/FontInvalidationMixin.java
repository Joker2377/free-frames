package dev.freeframes.optimize;

import dev.freeframes.SidebarText;
import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FontManager.class)
abstract class FontInvalidationMixin {
    @Inject(method = {"apply", "updateOptions"}, at = @At("HEAD"), require = 1)
    private void freeframes$invalidate(CallbackInfo ci) {
        SidebarText.invalidateFonts();
    }
}
